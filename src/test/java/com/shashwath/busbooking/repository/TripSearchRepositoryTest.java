package com.shashwath.busbooking.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class TripSearchRepositoryTest {

    private static final LocalDateTime DAY_START = LocalDateTime.of(2030, 1, 15, 0, 0);
    private static final LocalDateTime DAY_END = LocalDateTime.of(2030, 1, 16, 0, 0);
    private static final LocalDateTime LONG_BEFORE = LocalDateTime.of(2030, 1, 1, 10, 0);

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Bus bus;
    private Bus otherBus;
    private Route route;
    private Route returnRoute;

    @BeforeEach
    void saveBusesAndRoutes() {
        bus = entityManager.persist(new Bus("KA19AB1234", "Coastal Express", 2));
        otherBus = entityManager.persist(new Bus("KA19CD5678", "Night Rider", 3));
        route = entityManager.persist(new Route("Mangalore", "Bengaluru"));
        returnRoute = entityManager.persist(new Route("Bengaluru", "Mangalore"));
    }

    @Test
    void onlyTripsOfTheRouteAndDayAreFoundWithTheirFreeSeats() {
        saveTrip(bus, route, DAY_START.minusMinutes(1));
        Trip last = saveTrip(bus, route, DAY_END.minusMinutes(1));
        Trip first = saveTrip(bus, route, DAY_START);
        saveTrip(bus, route, DAY_END);
        saveTrip(bus, returnRoute, DAY_START.plusHours(12));
        entityManager.flush();
        // The entity offers no way to book a seat yet.
        int booked = jdbcTemplate.update(
                "update trip_seats set status = 'BOOKED' where trip_id = ? and seat_number in ('1A', '2C')",
                first.getId());
        assertThat(booked).isEqualTo(2);
        entityManager.clear();

        List<TripWithFreeSeats> found = search("Mangalore", "Bengaluru", LONG_BEFORE);

        assertThat(found).extracting(result -> result.getTrip().getId())
                .containsExactly(first.getId(), last.getId());
        assertThat(found).extracting(TripWithFreeSeats::getFreeSeats).containsExactly(6L, 8L);
    }

    @Test
    void citiesAreComparedIgnoringCase() {
        Trip trip = saveTrip(bus, route, DAY_START.plusHours(21));

        assertThat(search("mangalore", "BENGALURU", LONG_BEFORE))
                .extracting(result -> result.getTrip().getId())
                .containsExactly(trip.getId());
    }

    @Test
    void tripsThatHaveLeftAreNotFound() {
        saveTrip(bus, route, DAY_START.plusHours(8));
        Trip later = saveTrip(bus, route, DAY_START.plusHours(21));

        assertThat(search("Mangalore", "Bengaluru", DAY_START.plusHours(12)))
                .extracting(result -> result.getTrip().getId())
                .containsExactly(later.getId());
    }

    @Test
    void searchNeedsOneStatementIncludingBusAndRoute() {
        saveTrip(bus, route, DAY_START.plusHours(8));
        saveTrip(otherBus, route, DAY_START.plusHours(21));
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManager().getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        List<TripWithFreeSeats> found = search("Mangalore", "Bengaluru", LONG_BEFORE);

        assertThat(found).extracting(result -> result.getTrip().getBus().getName())
                .containsExactly("Coastal Express", "Night Rider");
        assertThat(found).extracting(result -> result.getTrip().getRoute().getOrigin())
                .containsExactly("Mangalore", "Mangalore");
        assertThat(found).extracting(TripWithFreeSeats::getFreeSeats).containsExactly(8L, 12L);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void onlyARunningHoldMakesASeatUnavailable() {
        Trip trip = saveTrip(bus, route, DAY_START.plusHours(21));
        Instant now = toInstant(LONG_BEFORE);
        tripSeatRepository.findByTripIdAndSeatNumberForUpdate(trip.getId(), "1A").orElseThrow()
                .hold("running", now.plusSeconds(1));
        tripSeatRepository.findByTripIdAndSeatNumberForUpdate(trip.getId(), "1B").orElseThrow()
                .hold("expired", now);
        entityManager.flush();
        entityManager.clear();

        assertThat(search("Mangalore", "Bengaluru", LONG_BEFORE))
                .extracting(TripWithFreeSeats::getFreeSeats)
                .containsExactly(7L);
    }

    private static Instant toInstant(LocalDateTime time) {
        return time.atZone(ZoneId.of("Asia/Kolkata")).toInstant();
    }

    private List<TripWithFreeSeats> search(String origin, String destination, LocalDateTime now) {
        return tripRepository.search(origin, destination, DAY_START, DAY_END, now, toInstant(now));
    }

    private Trip saveTrip(Bus tripBus, Route tripRoute, LocalDateTime departure) {
        Trip trip = entityManager.persist(new Trip(
                tripBus, tripRoute, departure, departure.plusHours(8), new BigDecimal("850.00")));
        TripSeat.forTrip(trip).forEach(entityManager::persist);
        return trip;
    }
}
