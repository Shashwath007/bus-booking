package com.shashwath.busbooking.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class TripSeatTest {

    @Test
    void forTripCreatesEverySeatOfTheBusInOrder() {
        Trip trip = new Trip(
                new Bus("KA19AB1234", "Coastal Express", 10),
                new Route("Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"));

        List<TripSeat> seats = TripSeat.forTrip(trip);

        assertThat(seats).hasSize(40);
        assertThat(seats.get(0).getSeatNumber()).isEqualTo("1A");
        assertThat(seats.get(4).getSeatNumber()).isEqualTo("2A");
        assertThat(seats.get(39).getSeatNumber()).isEqualTo("10D");
        assertThat(seats).extracting(TripSeat::getSeatNumber).doesNotHaveDuplicates();
        assertThat(seats).extracting(TripSeat::getStatus).containsOnly(SeatStatus.FREE);
    }

    @Test
    void holdCountsAsFreeFromTheMomentItExpires() {
        Trip trip = new Trip(
                new Bus("KA19AB1234", "Coastal Express", 1),
                new Route("Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"));
        TripSeat seat = TripSeat.forTrip(trip).get(0);
        Instant expiresAt = Instant.parse("2030-01-01T10:05:00Z");

        assertThat(seat.statusAt(expiresAt)).isEqualTo(SeatStatus.FREE);

        seat.hold("token", expiresAt);

        assertThat(seat.statusAt(expiresAt.minusSeconds(1))).isEqualTo(SeatStatus.HELD);
        assertThat(seat.statusAt(expiresAt)).isEqualTo(SeatStatus.FREE);
    }

    @Test
    void bookedSeatNoLongerHasAHold() {
        Trip trip = new Trip(
                new Bus("KA19AB1234", "Coastal Express", 1),
                new Route("Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"));
        TripSeat seat = TripSeat.forTrip(trip).get(0);
        seat.hold("token", Instant.parse("2030-01-01T10:05:00Z"));

        seat.book();

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.BOOKED);
        assertThat(seat.getHoldToken()).isNull();
        assertThat(seat.getHoldExpiresAt()).isNull();
    }

    @Test
    void releasedSeatNoLongerHasAHold() {
        Trip trip = new Trip(
                new Bus("KA19AB1234", "Coastal Express", 1),
                new Route("Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"));
        TripSeat seat = TripSeat.forTrip(trip).get(0);
        seat.hold("token", Instant.parse("2030-01-01T10:05:00Z"));

        seat.release();

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.FREE);
        assertThat(seat.getHoldToken()).isNull();
        assertThat(seat.getHoldExpiresAt()).isNull();
    }
}
