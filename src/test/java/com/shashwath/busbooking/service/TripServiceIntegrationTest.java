package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;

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
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// Not transactional, so that the test sees what the service really committed.
@SpringBootTest
class TripServiceIntegrationTest {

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
    private Clock clock;

    private Bus bus;
    private Route route;
    private Long tripId;

    @BeforeEach
    void saveBusAndRoute() {
        bus = busRepository.save(new Bus("KA19AB1234", "Coastal Express", 10));
        route = routeRepository.save(new Route("Mangalore", "Bengaluru"));
    }

    @AfterEach
    void deleteOwnData() {
        if (tripId != null) {
            tripSeatRepository.deleteAll(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId));
            tripRepository.deleteById(tripId);
        }
        busRepository.delete(bus);
        routeRepository.delete(route);
    }

    @Test
    void createdTripIsStoredWithAllItsSeats() {
        LocalDateTime departure = LocalDateTime.now(clock).plusDays(30);

        tripId = tripService.create(new CreateTripRequest(
                bus.getId(), route.getId(), departure, departure.plusHours(8), new BigDecimal("850"))).id();

        assertThat(tripRepository.existsById(tripId)).isTrue();
        List<TripSeat> seats = tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId);
        assertThat(seats).hasSize(40);
        assertThat(seats).extracting(TripSeat::getStatus).containsOnly(SeatStatus.FREE);
    }
}
