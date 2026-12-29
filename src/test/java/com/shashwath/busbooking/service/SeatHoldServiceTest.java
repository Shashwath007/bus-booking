package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shashwath.busbooking.dto.SeatHoldResponse;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.NotFoundException;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SeatHoldServiceTest {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final LocalDateTime LOCAL_NOW = LocalDateTime.of(2030, 1, 1, 10, 0);
    private static final Instant NOW = LOCAL_NOW.atZone(INDIA).toInstant();

    @Mock
    private TripRepository tripRepository;

    @Mock
    private TripSeatRepository tripSeatRepository;

    private SeatHoldService seatHoldService;

    @BeforeEach
    void createServiceWithFixedClock() {
        seatHoldService = new SeatHoldService(
                tripRepository, tripSeatRepository, Clock.fixed(NOW, INDIA), Duration.ofMinutes(5));
    }

    @Test
    void freeSeatIsHeldForTheConfiguredTime() {
        TripSeat seat = existingSeat();

        SeatHoldResponse response = seatHoldService.hold(1L, "1a");

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(response.tripId()).isEqualTo(1L);
        assertThat(response.seatNumber()).isEqualTo("1A");
        assertThat(response.holdToken()).isNotBlank().isEqualTo(seat.getHoldToken());
        assertThat(response.expiresAt()).isEqualTo(NOW.plusSeconds(300)).isEqualTo(seat.getHoldExpiresAt());
    }

    @Test
    void expiredHoldCanBeTakenOver() {
        TripSeat seat = existingSeat();
        seat.hold("old token", NOW);

        SeatHoldResponse response = seatHoldService.hold(1L, "1A");

        assertThat(response.holdToken()).isNotEqualTo("old token").isEqualTo(seat.getHoldToken());
        assertThat(seat.statusAt(NOW)).isEqualTo(SeatStatus.HELD);
    }

    @Test
    void runningHoldIsKept() {
        TripSeat seat = existingSeat();
        seat.hold("old token", NOW.plusSeconds(1));

        assertThatThrownBy(() -> seatHoldService.hold(1L, "1A"))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Someone else is holding this seat right now");
        assertThat(seat.getHoldToken()).isEqualTo("old token");
    }

    @Test
    void bookedSeatCannotBeHeld() {
        TripSeat seat = existingSeat();
        ReflectionTestUtils.setField(seat, "status", SeatStatus.BOOKED);

        assertThatThrownBy(() -> seatHoldService.hold(1L, "1A"))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This seat is already booked");
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.BOOKED);
    }

    @Test
    void tripThatLeavesNowIsRejected() {
        when(tripRepository.findById(1L)).thenReturn(Optional.of(tripLeavingAt(LOCAL_NOW)));

        assertThatThrownBy(() -> seatHoldService.hold(1L, "1A"))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This trip has already left");
        verifyNoInteractions(tripSeatRepository);
    }

    @Test
    void unknownTripIsNotFound() {
        when(tripRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> seatHoldService.hold(999L, "1A"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("There is no trip with this id");
    }

    @Test
    void unknownSeatIsNotFound() {
        when(tripRepository.findById(1L)).thenReturn(Optional.of(tripLeavingAt(LOCAL_NOW.plusDays(1))));
        when(tripSeatRepository.findByTripIdAndSeatNumberForUpdate(1L, "99Z")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> seatHoldService.hold(1L, "99Z"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("There is no seat with this number on this trip");
    }

    @Test
    void releaseWithTheRightTokenFreesTheSeat() {
        TripSeat seat = TripSeat.forTrip(tripLeavingAt(LOCAL_NOW.plusDays(1))).get(0);
        seat.hold("token", NOW.plusSeconds(1));
        when(tripSeatRepository.findByTripIdAndSeatNumberForUpdate(1L, "1A")).thenReturn(Optional.of(seat));

        seatHoldService.release(1L, "1a", "token");

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.FREE);
        assertThat(seat.getHoldToken()).isNull();
    }

    @Test
    void releaseWithAWrongTokenChangesNothing() {
        TripSeat seat = TripSeat.forTrip(tripLeavingAt(LOCAL_NOW.plusDays(1))).get(0);
        seat.hold("token", NOW.plusSeconds(1));
        when(tripSeatRepository.findByTripIdAndSeatNumberForUpdate(1L, "1A")).thenReturn(Optional.of(seat));

        seatHoldService.release(1L, "1A", "wrong");

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(seat.getHoldToken()).isEqualTo("token");
    }

    @Test
    void releaseOfAnUnknownSeatIsNotFound() {
        when(tripSeatRepository.findByTripIdAndSeatNumberForUpdate(1L, "99Z")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> seatHoldService.release(1L, "99Z", "token"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("There is no seat with this number on this trip");
    }

    private TripSeat existingSeat() {
        Trip trip = tripLeavingAt(LOCAL_NOW.plusDays(1));
        TripSeat seat = TripSeat.forTrip(trip).get(0);
        when(tripRepository.findById(1L)).thenReturn(Optional.of(trip));
        when(tripSeatRepository.findByTripIdAndSeatNumberForUpdate(1L, "1A")).thenReturn(Optional.of(seat));
        return seat;
    }

    private static Trip tripLeavingAt(LocalDateTime departure) {
        return new Trip(new Bus("KA19AB1234", "Coastal Express", 2), new Route("Mangalore", "Bengaluru"),
                departure, departure.plusHours(8), new BigDecimal("850.00"));
    }
}
