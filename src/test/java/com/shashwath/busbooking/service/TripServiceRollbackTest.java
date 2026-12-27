package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// Not transactional, because a surrounding transaction would hide whether the service rolls back.
@SpringBootTest
class TripServiceRollbackTest {

    @Autowired
    private TripService tripService;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private BusRepository busRepository;

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private Clock clock;

    @MockitoBean
    private TripSeatRepository tripSeatRepository;

    private Bus bus;
    private Route route;

    @BeforeEach
    void saveBusAndRoute() {
        bus = busRepository.save(new Bus("KA19AB1234", "Coastal Express", 10));
        route = routeRepository.save(new Route("Mangalore", "Bengaluru"));
    }

    @AfterEach
    void deleteOwnData() {
        // Only a failed rollback leaves a trip behind, and it would block deleting the bus.
        tripRepository.deleteAll();
        busRepository.delete(bus);
        routeRepository.delete(route);
    }

    @Test
    void tripIsRolledBackWhenItsSeatsCannotBeSaved() {
        when(tripSeatRepository.saveAll(any())).thenThrow(new IllegalStateException("seats not saved"));
        long tripsBefore = tripRepository.count();
        LocalDateTime departure = LocalDateTime.now(clock).plusDays(30);
        CreateTripRequest request = new CreateTripRequest(
                bus.getId(), route.getId(), departure, departure.plusHours(8), new BigDecimal("850"));

        assertThatThrownBy(() -> tripService.create(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("seats not saved");

        assertThat(tripRepository.count()).isEqualTo(tripsBefore);
    }
}
