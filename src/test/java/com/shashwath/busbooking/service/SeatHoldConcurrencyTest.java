package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.dto.SeatHoldResponse;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

// Not transactional, because other threads cannot see uncommitted data.
@SpringBootTest
class SeatHoldConcurrencyTest {

    private static final int REQUESTS = 20;
    private static final long MAX_WAIT_SECONDS = 20;

    @Autowired
    private SeatHoldService seatHoldService;

    @Autowired
    private TripService tripService;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private BusRepository busRepository;

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private Clock clock;

    private ExecutorService executor;
    private Bus bus;
    private Route route;
    private Long tripId;

    @BeforeEach
    void createTrip() {
        executor = Executors.newFixedThreadPool(REQUESTS);
        bus = busRepository.save(new Bus("KA19AB1234", "Coastal Express", 2));
        route = routeRepository.save(new Route("Mangalore", "Bengaluru"));
        LocalDateTime departure = LocalDateTime.now(clock).plusDays(30);
        tripId = tripService.create(new CreateTripRequest(
                bus.getId(), route.getId(), departure, departure.plusHours(8), new BigDecimal("850"))).id();
    }

    @AfterEach
    void stopThreadsAndDeleteOwnData() throws InterruptedException {
        executor.shutdownNow();
        assertThat(executor.awaitTermination(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        if (tripId != null) {
            tripSeatRepository.deleteAll(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId));
            tripRepository.deleteById(tripId);
        }
        busRepository.delete(bus);
        routeRepository.delete(route);
    }

    @Test
    void withoutALockBothRequestsSucceedAndOneHoldIsLost() throws Exception {
        Long seatId = storedSeat("1A").getId();
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);

        Future<String> first = executor.submit(() -> holdWithoutLock(seatId, "first", bothHaveRead));
        Future<String> second = executor.submit(() -> holdWithoutLock(seatId, "second", bothHaveRead));

        assertThat(first.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isEqualTo("first");
        assertThat(second.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isEqualTo("second");
        assertThat(storedTokens()).hasSize(1).containsAnyOf("first", "second");
    }

    @RepeatedTest(5)
    void onlyOneOfManyRequestsGetsTheSeat() throws Exception {
        CountDownLatch ready = new CountDownLatch(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<SeatHoldResponse>> requests = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            requests.add(executor.submit(() -> {
                ready.countDown();
                assertThat(start.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
                return seatHoldService.hold(tripId, "1A");
            }));
        }
        assertThat(ready.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        List<String> winningTokens = new ArrayList<>();
        List<Throwable> failures = new ArrayList<>();
        for (Future<SeatHoldResponse> request : requests) {
            try {
                winningTokens.add(request.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS).holdToken());
            } catch (ExecutionException ex) {
                failures.add(ex.getCause());
            }
        }

        assertThat(winningTokens).as("requests that got the seat").hasSize(1);
        assertThat(failures).hasSize(REQUESTS - 1).hasOnlyElementsOfType(ConflictException.class);
        assertThat(storedTokens()).isEqualTo(winningTokens);
    }

    @Test
    void lockedSeatBlocksOnlyRequestsForTheSameSeat() {
        transactionTemplate.executeWithoutResult(status -> {
            tripSeatRepository.findByTripIdAndSeatNumberForUpdate(tripId, "1A").orElseThrow();

            long startedAt = System.nanoTime();
            Future<SeatHoldResponse> sameSeat = executor.submit(() -> seatHoldService.hold(tripId, "1A"));
            Future<SeatHoldResponse> otherSeat = executor.submit(() -> seatHoldService.hold(tripId, "1B"));

            assertThat(otherSeat).succeedsWithin(Duration.ofSeconds(MAX_WAIT_SECONDS))
                    .extracting(SeatHoldResponse::seatNumber).isEqualTo("1B");
            assertThat(sameSeat.isDone()).as("request for the locked seat has finished").isFalse();
            assertThatThrownBy(() -> sameSeat.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(PessimisticLockingFailureException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isGreaterThan(Duration.ofSeconds(2));
        });

        assertThat(storedSeat("1A").getStatus()).isEqualTo(SeatStatus.FREE);
        assertThat(storedSeat("1B").getStatus()).isEqualTo(SeatStatus.HELD);
    }

    private String holdWithoutLock(Long seatId, String token, CyclicBarrier bothHaveRead) {
        return transactionTemplate.execute(status -> {
            TripSeat seat = tripSeatRepository.findById(seatId).orElseThrow();
            assertThat(seat.statusAt(clock.instant())).isEqualTo(SeatStatus.FREE);
            try {
                bothHaveRead.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS);
            } catch (Exception ex) {
                throw new IllegalStateException("The other request did not read the seat in time", ex);
            }
            seat.hold(token, clock.instant().plusSeconds(300));
            return token;
        });
    }

    private TripSeat storedSeat(String seatNumber) {
        return storedSeats().stream()
                .filter(seat -> seat.getSeatNumber().equals(seatNumber))
                .findFirst().orElseThrow();
    }

    private List<String> storedTokens() {
        return storedSeats().stream()
                .filter(seat -> seat.getStatus() == SeatStatus.HELD)
                .map(TripSeat::getHoldToken)
                .toList();
    }

    private List<TripSeat> storedSeats() {
        return tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId);
    }
}
