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
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// Not transactional, so that the test sees what the service really committed.
@SpringBootTest
class SeatHoldIntegrationTest {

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
    private Clock clock;

    private Bus bus;
    private Route route;
    private Long tripId;

    @BeforeEach
    void createTrip() {
        bus = busRepository.save(new Bus("KA19AB1234", "Coastal Express", 2));
        route = routeRepository.save(new Route("Mangalore", "Bengaluru"));
        LocalDateTime departure = LocalDateTime.now(clock).plusDays(30);
        tripId = tripService.create(new CreateTripRequest(
                bus.getId(), route.getId(), departure, departure.plusHours(8), new BigDecimal("850"))).id();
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
    void holdIsStoredAndBlocksASecondHold() {
        SeatHoldResponse hold = seatHoldService.hold(tripId, "1A");

        TripSeat stored = tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId).get(0);
        assertThat(stored.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(stored.getHoldToken()).isEqualTo(hold.holdToken());
        assertThatThrownBy(() -> seatHoldService.hold(tripId, "1A")).isInstanceOf(ConflictException.class);
    }
}
