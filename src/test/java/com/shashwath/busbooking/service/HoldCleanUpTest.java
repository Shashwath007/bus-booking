package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

// Not transactional, because other threads cannot see uncommitted data.
@SpringBootTest
class HoldCleanUpTest {

    private static final long MAX_WAIT_SECONDS = 20;

    @Autowired
    private HoldCleanUpJob holdCleanUpJob;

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
        executor = Executors.newSingleThreadExecutor();
        bus = busRepository.save(new Bus("KA19AB1234", "Coastal Express", 2));
        route = routeRepository.save(new Route("Mangalore", "Bengaluru"));
        LocalDateTime departure = LocalDateTime.now(clock).plusDays(30);
        tripId = tripService.create(new CreateTripRequest(
                bus.getId(), route.getId(), departure, departure.plusHours(8), new BigDecimal("850"))).id();
    }

    @AfterEach
    void stopThreadAndDeleteOwnData() throws InterruptedException {
        executor.shutdownNow();
        assertThat(executor.awaitTermination(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        if (tripId != null) {
            tripSeatRepository.deleteAll(storedSeats());
            tripRepository.deleteById(tripId);
        }
        busRepository.delete(bus);
        routeRepository.delete(route);
    }

    @Test
    void jobReleasesOnlyExpiredHolds() {
        holdSeat("1A", "expired", clock.instant().minusSeconds(1));
        holdSeat("1B", "running", clock.instant().plusSeconds(300));

        holdCleanUpJob.releaseExpiredHolds();

        List<TripSeat> seats = storedSeats();
        assertThat(seats.get(0).getStatus()).isEqualTo(SeatStatus.FREE);
        assertThat(seats.get(0).getHoldToken()).isNull();
        assertThat(seats.get(1).getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(seats.get(1).getHoldToken()).isEqualTo("running");
    }

    @Test
    void cleanUpNeverFreesASeatThatIsBeingBooked() throws Exception {
        holdSeat("1A", "expired", clock.instant().minusSeconds(1));

        Future<Integer> cleanUp = transactionTemplate.execute(status -> {
            TripSeat seat = tripSeatRepository.findByTripIdAndSeatNumberForUpdate(tripId, "1A").orElseThrow();
            Future<Integer> waiting = executor.submit(() -> seatHoldService.releaseExpiredHolds());
            assertThatThrownBy(() -> waiting.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            seat.book();
            return waiting;
        });

        assertThat(cleanUp.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isZero();
        assertThat(storedSeats().get(0).getStatus()).isEqualTo(SeatStatus.BOOKED);
    }

    private void holdSeat(String seatNumber, String token, Instant expiresAt) {
        transactionTemplate.executeWithoutResult(status -> tripSeatRepository
                .findByTripIdAndSeatNumberForUpdate(tripId, seatNumber).orElseThrow()
                .hold(token, expiresAt));
    }

    private List<TripSeat> storedSeats() {
        return tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId);
    }
}
