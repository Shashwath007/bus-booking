package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.dto.TripResponse;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// Not transactional, because other threads cannot see uncommitted data.
@SpringBootTest
class TripServiceConcurrencyTest {

    private static final int REQUESTS = 10;
    private static final long MAX_WAIT_SECONDS = 20;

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
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private ExecutorService executor;
    private Bus bus;
    private Route route;

    @BeforeEach
    void saveBusAndRoute() {
        executor = Executors.newFixedThreadPool(REQUESTS);
        bus = busRepository.save(new Bus("KA19AB1234", "Coastal Express", 2));
        route = routeRepository.save(new Route("Mangalore", "Bengaluru"));
    }

    @AfterEach
    void stopThreadsAndDeleteOwnData() throws InterruptedException {
        executor.shutdownNow();
        assertThat(executor.awaitTermination(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        for (Long tripId : storedTripIds()) {
            tripSeatRepository.deleteAll(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId));
            tripRepository.deleteById(tripId);
        }
        busRepository.delete(bus);
        routeRepository.delete(route);
    }

    @RepeatedTest(5)
    void onlyOneOfManyOverlappingTripsIsCreated() throws Exception {
        LocalDateTime firstDeparture = LocalDateTime.now(clock).plusDays(30);
        CountDownLatch ready = new CountDownLatch(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TripResponse>> requests = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            // Different times, so that the unique constraint on bus and departure time cannot help.
            LocalDateTime departure = firstDeparture.plusMinutes(i);
            CreateTripRequest request = new CreateTripRequest(
                    bus.getId(), route.getId(), departure, departure.plusHours(8), new BigDecimal("850"));
            requests.add(executor.submit(() -> {
                ready.countDown();
                assertThat(start.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
                return tripService.create(request);
            }));
        }
        assertThat(ready.await(MAX_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        List<Long> createdTripIds = new ArrayList<>();
        List<Throwable> failures = new ArrayList<>();
        for (Future<TripResponse> request : requests) {
            try {
                createdTripIds.add(request.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS).id());
            } catch (ExecutionException ex) {
                failures.add(ex.getCause());
            }
        }

        assertThat(createdTripIds).as("trips that were created").hasSize(1);
        assertThat(failures).hasSize(REQUESTS - 1).hasOnlyElementsOfType(ConflictException.class);
        assertThat(storedTripIds()).isEqualTo(createdTripIds);
        assertThat(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(createdTripIds.get(0)))
                .hasSize(bus.getTotalSeats());
    }

    private List<Long> storedTripIds() {
        return jdbcTemplate.queryForList("select id from trips where bus_id = ?", Long.class, bus.getId());
    }
}
