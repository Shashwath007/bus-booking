package com.shashwath.busbooking.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.entity.Booking;
import com.shashwath.busbooking.entity.BookingStatus;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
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
class BookingRepositoryTest {

    private static final Instant CREATED_AT = Instant.parse("2030-01-01T04:30:00Z");

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private List<TripSeat> seats;

    @BeforeEach
    void saveTripWithSeats() {
        Bus bus = entityManager.persist(new Bus("KA19AB1234", "Coastal Express", 1));
        Route route = entityManager.persist(new Route("Mangalore", "Bengaluru"));
        Trip trip = entityManager.persist(new Trip(bus, route,
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00")));
        seats = tripSeatRepository.saveAll(TripSeat.forTrip(trip));
    }

    @Test
    void savedBookingCanBeReadBackByItsHoldToken() {
        bookingRepository.save(booking("K7MPX2RD", seats.get(0), "token"));
        entityManager.flush();
        entityManager.clear();

        Booking found = bookingRepository.findByHoldToken("token").orElseThrow();

        assertThat(found.getReference()).isEqualTo("K7MPX2RD");
        assertThat(found.getTripSeat().getSeatNumber()).isEqualTo("1A");
        assertThat(found.getPassengerName()).isEqualTo("Asha Rao");
        assertThat(found.getEmail()).isEqualTo("asha@example.com");
        assertThat(found.getFare()).isEqualTo(new BigDecimal("850.00"));
        assertThat(found.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(found.getCreatedAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void secondBookingWithTheSameHoldTokenIsRejected() {
        bookingRepository.saveAndFlush(booking("K7MPX2RD", seats.get(0), "token"));

        assertThatThrownBy(() -> bookingRepository.saveAndFlush(booking("W4HNT9QC", seats.get(1), "token")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("UK_BOOKINGS_HOLD_TOKEN");
    }

    @Test
    void secondBookingWithTheSameReferenceIsRejected() {
        bookingRepository.saveAndFlush(booking("K7MPX2RD", seats.get(0), "token"));

        assertThatThrownBy(() -> bookingRepository.saveAndFlush(booking("K7MPX2RD", seats.get(1), "other token")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("UK_BOOKINGS_REFERENCE");
    }

    @Test
    void cancelledBookingCanBeReadBackByItsReference() {
        Booking booking = booking("K7MPX2RD", seats.get(0), "token");
        booking.cancel(CREATED_AT.plusSeconds(60));
        bookingRepository.save(booking);
        entityManager.flush();
        entityManager.clear();

        Booking found = bookingRepository.findByReferenceForUpdate("K7MPX2RD").orElseThrow();

        assertThat(found.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(found.getCancelledAt()).isEqualTo(CREATED_AT.plusSeconds(60));
    }

    @Test
    void cancelledBookingWithoutATimeIsRejected() {
        bookingRepository.saveAndFlush(booking("K7MPX2RD", seats.get(0), "token"));

        assertThatThrownBy(() -> jdbcTemplate.update(
                "update bookings set status = 'CANCELLED' where reference = 'K7MPX2RD'"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("CK_BOOKINGS_CANCELLED");
    }

    private static Booking booking(String reference, TripSeat seat, String holdToken) {
        return new Booking(reference, seat, holdToken, "Asha Rao", "asha@example.com",
                new BigDecimal("850.00"), CREATED_AT);
    }
}
