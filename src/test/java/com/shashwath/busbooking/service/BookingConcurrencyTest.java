package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.shashwath.busbooking.dto.BookingResponse;
import com.shashwath.busbooking.dto.CancelBookingRequest;
import com.shashwath.busbooking.dto.CreateBookingRequest;
import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.entity.Booking;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.repository.BookingRepository;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

// Not transactional, because other threads cannot see uncommitted data.
@SpringBootTest
class BookingConcurrencyTest {

    private static final int REQUESTS = 10;
    private static final long MAX_WAIT_SECONDS = 20;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private SeatHoldService seatHoldService;

    @Autowired
    private TripService tripService;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private BusRepository busRepository;

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
            jdbcTemplate.update(
                    "delete from bookings where trip_seat_id in (select id from trip_seats where trip_id = ?)", tripId);
            tripSeatRepository.deleteAll(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId));
            tripRepository.deleteById(tripId);
        }
        busRepository.delete(bus);
        routeRepository.delete(route);
    }

    @RepeatedTest(5)
    void confirmingTheSameHoldManyTimesGivesOneBooking() throws Exception {
        CreateBookingRequest confirmation = new CreateBookingRequest(
                seatHoldService.hold(tripId, "1A").holdToken(), "Asha Rao", "asha@example.com");
        CountDownLatch ready = new CountDownLatch(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<BookingResponse>> requests = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            requests.add(executor.submit(() -> {
                ready.countDown();
                assertThat(start.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
                return bookingService.confirm(confirmation);
            }));
        }
        assertThat(ready.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        List<String> references = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        for (Future<BookingResponse> request : requests) {
            try {
                references.add(request.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS).reference());
            } catch (ExecutionException ex) {
                failures.add(ex.getCause().getClass().getSimpleName());
            }
        }

        // All three are always reported, because together they show which protection failed.
        assertSoftly(softly -> {
            softly.assertThat(failures).as("failed requests").isEmpty();
            softly.assertThat(references).as("returned references").hasSize(REQUESTS).containsOnly(references.get(0));
            softly.assertThat(storedReferences()).as("stored bookings").hasSize(1).contains(references.get(0));
        });
    }

    @Test
    void waitingCancellationSeesTheFinishedOne() throws Exception {
        String reference = bookingService.confirm(new CreateBookingRequest(
                seatHoldService.hold(tripId, "1A").holdToken(), "Asha Rao", "asha@example.com")).reference();
        Instant oneMinuteAgo = clock.instant().minusSeconds(60).truncatedTo(ChronoUnit.SECONDS);

        Future<BookingResponse> cancellation = transactionTemplate.execute(status -> {
            Booking booking = bookingRepository.findByReferenceForUpdate(reference).orElseThrow();
            Future<BookingResponse> waiting = executor.submit(
                    () -> bookingService.cancel(reference, new CancelBookingRequest("asha@example.com")));
            assertThatThrownBy(() -> waiting.get(500, TimeUnit.MILLISECONDS))
                    .as("the other cancellation is still waiting").isInstanceOf(TimeoutException.class);
            booking.cancel(oneMinuteAgo);
            booking.getTripSeat().release();
            return waiting;
        });

        assertThat(cancellation.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS).cancelledAt()).isEqualTo(oneMinuteAgo);
    }

    private List<String> storedReferences() {
        return jdbcTemplate.queryForList("""
                select b.reference from bookings b
                join trip_seats s on s.id = b.trip_seat_id
                where s.trip_id = ?""", String.class, tripId);
    }
}
