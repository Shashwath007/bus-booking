package com.shashwath.busbooking.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
class TripSeatRepositoryTest {

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Route route;

    @BeforeEach
    void saveRoute() {
        route = entityManager.persist(new Route("Mangalore", "Bengaluru"));
    }

    @Test
    void seatsAreFoundPerTripInSeatOrder() {
        Trip largeTrip = saveTrip("KA19AB1234", 10);
        Trip smallTrip = saveTrip("KA19CD5678", 2);
        List<String> expectedNumbers = TripSeat.forTrip(largeTrip).stream().map(TripSeat::getSeatNumber).toList();

        // Saved in reverse, so that the order of the result can only come from the query.
        tripSeatRepository.saveAll(TripSeat.forTrip(largeTrip).reversed());
        tripSeatRepository.saveAll(TripSeat.forTrip(smallTrip));
        entityManager.flush();
        entityManager.clear();

        List<TripSeat> largeTripSeats =
                tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(largeTrip.getId());
        assertThat(largeTripSeats).hasSize(40);
        assertThat(largeTripSeats).extracting(TripSeat::getSeatNumber)
                .containsExactlyElementsOf(expectedNumbers)
                .containsSubsequence("2A", "10A");
        assertThat(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(smallTrip.getId())).hasSize(8);
    }

    @Test
    void savingTheSeatsOfATripTwiceIsRejected() {
        Trip trip = saveTrip("KA19AB1234", 10);
        tripSeatRepository.saveAllAndFlush(TripSeat.forTrip(trip));

        assertThatThrownBy(() -> tripSeatRepository.saveAllAndFlush(TripSeat.forTrip(trip)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void holdCanBeReadBack() {
        Trip trip = saveTrip("KA19AB1234", 2);
        Instant expiresAt = Instant.parse("2030-01-01T10:05:00Z");
        List<TripSeat> seats = TripSeat.forTrip(trip);
        seats.get(0).hold("3f2b8c1e-5d47-4a9b-8e60-1c7d9f2a4b35", expiresAt);
        tripSeatRepository.saveAll(seats);
        entityManager.flush();
        entityManager.clear();

        TripSeat found = tripSeatRepository.findByTripIdAndSeatNumberForUpdate(trip.getId(), "1A").orElseThrow();

        assertThat(found.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(found.getHoldToken()).isEqualTo("3f2b8c1e-5d47-4a9b-8e60-1c7d9f2a4b35");
        assertThat(found.getHoldExpiresAt()).isEqualTo(expiresAt);
    }

    @Test
    void heldSeatWithoutATokenIsRejected() {
        Trip trip = saveTrip("KA19AB1234", 2);
        tripSeatRepository.saveAllAndFlush(TripSeat.forTrip(trip));

        assertThatThrownBy(() -> jdbcTemplate.update(
                "update trip_seats set status = 'HELD' where trip_id = ? and seat_number = '1A'", trip.getId()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("CK_TRIP_SEATS_HOLD");
    }

    @Test
    void cleanUpReleasesOnlyExpiredHolds() {
        Trip trip = saveTrip("KA19AB1234", 2);
        Instant now = Instant.parse("2030-01-01T10:05:00Z");
        List<TripSeat> seats = TripSeat.forTrip(trip);
        seats.get(0).hold("expired", now.minusSeconds(1));
        seats.get(1).hold("expires now", now);
        seats.get(2).hold("running", now.plusSeconds(1));
        seats.get(3).book();
        tripSeatRepository.saveAll(seats);
        entityManager.flush();
        entityManager.clear();

        int released = tripSeatRepository.releaseExpiredHolds(now);

        assertThat(released).isEqualTo(2);
        List<TripSeat> stored = tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(trip.getId());
        assertThat(stored.subList(0, 5)).extracting(TripSeat::getStatus).containsExactly(
                SeatStatus.FREE, SeatStatus.FREE, SeatStatus.HELD, SeatStatus.BOOKED, SeatStatus.FREE);
        assertThat(stored.subList(0, 5)).extracting(TripSeat::getHoldToken).containsExactly(
                null, null, "running", null, null);
        assertThat(stored.get(2).getHoldExpiresAt()).isEqualTo(now.plusSeconds(1));
    }

    private Trip saveTrip(String registrationNumber, int seatRows) {
        Bus bus = entityManager.persist(new Bus(registrationNumber, "Coastal Express", seatRows));
        return entityManager.persist(new Trip(
                bus,
                route,
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00")));
    }
}
