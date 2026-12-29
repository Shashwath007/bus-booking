package com.shashwath.busbooking.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.shashwath.busbooking.entity.Booking;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class BookingHistoryRepositoryTest {

    private static final Instant CREATED_AT = Instant.parse("2030-01-01T04:30:00Z");
    private static final Sort NEWEST_FIRST = Sort.by("createdAt", "id").descending();

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @BeforeEach
    void saveBookings() {
        Bus bus = entityManager.persist(new Bus("KA19AB1234", "Coastal Express", 1));
        Route route = entityManager.persist(new Route("Mangalore", "Bengaluru"));
        Trip trip = entityManager.persist(new Trip(bus, route,
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00")));
        List<TripSeat> seats = tripSeatRepository.saveAll(TripSeat.forTrip(trip));
        // The newest one is saved first, so that the order of the ids alone would be wrong.
        saveBooking("NEWEST22", seats.get(0), "asha@example.com", CREATED_AT.plusSeconds(60));
        saveBooking("FRST2222", seats.get(1), "asha@example.com", CREATED_AT);
        saveBooking("SECND222", seats.get(2), "asha@example.com", CREATED_AT);
        saveBooking("RAVIS222", seats.get(3), "ravi@example.com", CREATED_AT.plusSeconds(120));
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void pagesHoldTheBookingsOfOneEmailNewestFirst() {
        Page<Booking> firstPage = bookingRepository.findByEmail(
                "asha@example.com", PageRequest.of(0, 2, NEWEST_FIRST));
        Page<Booking> secondPage = bookingRepository.findByEmail(
                "asha@example.com", PageRequest.of(1, 2, NEWEST_FIRST));

        assertThat(firstPage).extracting(Booking::getReference).containsExactly("NEWEST22", "SECND222");
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(secondPage).extracting(Booking::getReference).containsExactly("FRST2222");
        assertThat(secondPage.getTotalElements()).isEqualTo(3);
    }

    @Test
    void pageIsLoadedWithOneStatementAndTheCount() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        Page<Booking> page = bookingRepository.findByEmail("asha@example.com", PageRequest.of(0, 2, NEWEST_FIRST));

        assertThat(page).hasSize(2).allSatisfy(booking -> {
            Trip trip = booking.getTripSeat().getTrip();
            assertThat(booking.getTripSeat().getSeatNumber()).startsWith("1");
            assertThat(trip.getBus().getName()).isEqualTo("Coastal Express");
            assertThat(trip.getRoute().getOrigin()).isEqualTo("Mangalore");
        });
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void existsOnlyForTheRightPair() {
        assertThat(bookingRepository.existsByReferenceAndEmail("NEWEST22", "asha@example.com")).isTrue();
        assertThat(bookingRepository.existsByReferenceAndEmail("NEWEST22", "ravi@example.com")).isFalse();
        assertThat(bookingRepository.existsByReferenceAndEmail("ZZZZZZZZ", "asha@example.com")).isFalse();
    }

    private void saveBooking(String reference, TripSeat seat, String email, Instant createdAt) {
        bookingRepository.save(new Booking(reference, seat, "token of " + reference, "Passenger", email,
                new BigDecimal("850.00"), createdAt));
    }
}
