package com.shashwath.busbooking.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class TripSeatRepositoryTest {

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private TestEntityManager entityManager;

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
