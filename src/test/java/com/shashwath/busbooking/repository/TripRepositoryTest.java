package com.shashwath.busbooking.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.Trip;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class TripRepositoryTest {

    private static final LocalDateTime DEPARTURE = LocalDateTime.of(2030, 1, 15, 21, 0);
    private static final LocalDateTime ARRIVAL = LocalDateTime.of(2030, 1, 16, 5, 30);
    private static final BigDecimal FARE = new BigDecimal("850.00");

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Bus bus;
    private Route route;

    @BeforeEach
    void saveBusAndRoute() {
        bus = entityManager.persist(new Bus("KA19AB1234", "Coastal Express", 10));
        route = entityManager.persist(new Route("Mangalore", "Bengaluru"));
    }

    @Test
    void savedTripCanBeReadBack() {
        Long id = tripRepository.save(new Trip(bus, route, DEPARTURE, ARRIVAL, FARE)).getId();
        assertThat(id).isNotNull();

        // Without this, the read would return the cached object instead of the stored row.
        entityManager.flush();
        entityManager.clear();

        Trip found = tripRepository.findById(id).orElseThrow();
        assertThat(found.getBus().getRegistrationNumber()).isEqualTo("KA19AB1234");
        assertThat(found.getRoute().getOrigin()).isEqualTo("Mangalore");
        assertThat(found.getRoute().getDestination()).isEqualTo("Bengaluru");
        assertThat(found.getDepartureTime()).isEqualTo(DEPARTURE);
        assertThat(found.getArrivalTime()).isEqualTo(ARRIVAL);
        assertThat(found.getFare()).isEqualByComparingTo(FARE);
    }

    @Test
    void secondTripOfTheSameBusAtTheSameTimeIsRejected() {
        tripRepository.saveAndFlush(new Trip(bus, route, DEPARTURE, ARRIVAL, FARE));

        assertThatThrownBy(() -> tripRepository.saveAndFlush(new Trip(bus, route, DEPARTURE, ARRIVAL, FARE)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void arrivalAtTheDepartureTimeIsRejected() {
        assertThatThrownBy(() -> tripRepository.saveAndFlush(new Trip(bus, route, DEPARTURE, DEPARTURE, FARE)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("CK_TRIPS_ARRIVAL_AFTER_DEPARTURE");
    }

    @Test
    void fareOfZeroIsRejected() {
        assertThatThrownBy(() -> tripRepository.saveAndFlush(
                new Trip(bus, route, DEPARTURE, ARRIVAL, BigDecimal.ZERO)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("CK_TRIPS_FARE");
    }

    @ParameterizedTest
    @CsvSource({
            "2030-01-15T22:00, 2030-01-16T06:00, true",
            "2030-01-15T20:00, 2030-01-15T21:30, true",
            "2030-01-15T20:00, 2030-01-16T06:30, true",
            "2030-01-16T05:30, 2030-01-16T14:00, false",
            "2030-01-15T12:00, 2030-01-15T21:00, false"
    })
    void overlapIsFoundForTheSameBus(LocalDateTime departure, LocalDateTime arrival, boolean overlap) {
        tripRepository.saveAndFlush(new Trip(bus, route, DEPARTURE, ARRIVAL, FARE));

        assertThat(tripRepository.existsByBusIdAndDepartureTimeBeforeAndArrivalTimeAfter(
                bus.getId(), arrival, departure)).isEqualTo(overlap);
    }

    @Test
    void differentBusAtTheSameTimeIsNoOverlap() {
        tripRepository.saveAndFlush(new Trip(bus, route, DEPARTURE, ARRIVAL, FARE));
        Bus otherBus = entityManager.persist(new Bus("KA19CD5678", "Night Rider", 8));

        assertThat(tripRepository.existsByBusIdAndDepartureTimeBeforeAndArrivalTimeAfter(
                otherBus.getId(), ARRIVAL, DEPARTURE)).isFalse();
    }
}
