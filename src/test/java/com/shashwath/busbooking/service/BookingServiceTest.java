package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shashwath.busbooking.dto.BookingHistoryRequest;
import com.shashwath.busbooking.dto.BookingResponse;
import com.shashwath.busbooking.dto.CancelBookingRequest;
import com.shashwath.busbooking.dto.CreateBookingRequest;
import com.shashwath.busbooking.dto.PageQuery;
import com.shashwath.busbooking.dto.PageResponse;
import com.shashwath.busbooking.entity.Booking;
import com.shashwath.busbooking.entity.BookingStatus;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.NotFoundException;
import com.shashwath.busbooking.repository.BookingRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final LocalDateTime LOCAL_NOW = LocalDateTime.of(2030, 1, 1, 10, 0);
    private static final Instant NOW = LOCAL_NOW.atZone(INDIA).toInstant();
    private static final CreateBookingRequest REQUEST =
            new CreateBookingRequest("token", "Asha Rao", "asha@example.com");
    private static final CancelBookingRequest CANCELLATION = new CancelBookingRequest("asha@example.com");

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private TripSeatRepository tripSeatRepository;

    @Mock
    private TripRepository tripRepository;

    @Mock
    private BookingReferenceGenerator referenceGenerator;

    private BookingService bookingService;

    @BeforeEach
    void createServiceWithFixedClock() {
        // The fraction shows that the time of the booking is cut to full seconds.
        bookingService = new BookingService(bookingRepository, tripSeatRepository, tripRepository,
                referenceGenerator, Clock.fixed(NOW.plusMillis(500), INDIA));
    }

    @Test
    void runningHoldBecomesABooking() {
        TripSeat seat = seatHeldUntil(NOW.plusSeconds(1), LOCAL_NOW.plusDays(1));
        when(tripSeatRepository.findByHoldTokenForUpdate("token")).thenReturn(Optional.of(seat));
        when(tripRepository.findWithBusAndRouteById(1L)).thenReturn(Optional.of(seat.getTrip()));
        when(referenceGenerator.next()).thenReturn("K7MPX2RD");
        when(bookingRepository.save(any(Booking.class))).then(returnsFirstArg());

        BookingResponse response = bookingService.confirm(REQUEST);

        ArgumentCaptor<Booking> saved = ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(saved.capture());
        assertThat(saved.getValue().getReference()).isEqualTo("K7MPX2RD");
        assertThat(saved.getValue().getTripSeat()).isSameAs(seat);
        assertThat(saved.getValue().getHoldToken()).isEqualTo("token");
        assertThat(saved.getValue().getPassengerName()).isEqualTo("Asha Rao");
        assertThat(saved.getValue().getEmail()).isEqualTo("asha@example.com");
        assertThat(saved.getValue().getFare()).isEqualTo(new BigDecimal("850.00"));
        assertThat(saved.getValue().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(response).isEqualTo(BookingResponse.from(saved.getValue()));
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.BOOKED);
    }

    @Test
    void expiredHoldIsRejected() {
        TripSeat seat = seatHeldUntil(NOW, LOCAL_NOW.plusDays(1));
        when(tripSeatRepository.findByHoldTokenForUpdate("token")).thenReturn(Optional.of(seat));

        assertThatThrownBy(() -> bookingService.confirm(REQUEST))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Your hold has ended. Please choose a seat again.");
        verify(bookingRepository, never()).save(any());
        assertThat(seat.getStatus()).isNotEqualTo(SeatStatus.BOOKED);
    }

    @Test
    void unknownTokenIsRejected() {
        when(tripSeatRepository.findByHoldTokenForUpdate("token")).thenReturn(Optional.empty());
        when(bookingRepository.findByHoldToken("token")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.confirm(REQUEST))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Your hold has ended. Please choose a seat again.");
    }

    @Test
    void repeatedRequestReturnsTheExistingBooking() {
        TripSeat seat = seatHeldUntil(NOW.plusSeconds(1), LOCAL_NOW.plusDays(1));
        Booking booking = new Booking("K7MPX2RD", seat, "token", "Asha Rao", "asha@example.com",
                new BigDecimal("850.00"), NOW.minusSeconds(60));
        when(tripSeatRepository.findByHoldTokenForUpdate("token")).thenReturn(Optional.empty());
        when(bookingRepository.findByHoldToken("token")).thenReturn(Optional.of(booking));

        assertThat(bookingService.confirm(REQUEST)).isEqualTo(BookingResponse.from(booking));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void tripThatHasLeftIsRejected() {
        TripSeat seat = seatHeldUntil(NOW.plusSeconds(1), LOCAL_NOW);
        when(tripSeatRepository.findByHoldTokenForUpdate("token")).thenReturn(Optional.of(seat));
        when(tripRepository.findWithBusAndRouteById(1L)).thenReturn(Optional.of(seat.getTrip()));

        assertThatThrownBy(() -> bookingService.confirm(REQUEST))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This trip has already left");
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void cancellationFreesTheSeat() {
        Booking booking = bookingOfTripLeavingAt(LOCAL_NOW.plusDays(1));
        when(bookingRepository.findByReferenceForUpdate("K7MPX2RD")).thenReturn(Optional.of(booking));
        when(tripRepository.findWithBusAndRouteById(1L)).thenReturn(Optional.of(booking.getTripSeat().getTrip()));

        BookingResponse response = bookingService.cancel("k7mpx2rd", CANCELLATION);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledAt()).isEqualTo(NOW);
        assertThat(response).isEqualTo(BookingResponse.from(booking));
        assertThat(booking.getTripSeat().getStatus()).isEqualTo(SeatStatus.FREE);
    }

    @Test
    void cancellationWithADifferentEmailIsNotFound() {
        Booking booking = bookingOfTripLeavingAt(LOCAL_NOW.plusDays(1));
        when(bookingRepository.findByReferenceForUpdate("K7MPX2RD")).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.cancel("K7MPX2RD", new CancelBookingRequest("ravi@example.com")))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("There is no booking with this reference and email");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.getCancelledAt()).isNull();
        assertThat(booking.getTripSeat().getStatus()).isEqualTo(SeatStatus.BOOKED);
    }

    @Test
    void cancellationOfAnUnknownReferenceIsNotFound() {
        when(bookingRepository.findByReferenceForUpdate("ZZZZZZZZ")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.cancel("ZZZZZZZZ", CANCELLATION))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("There is no booking with this reference and email");
    }

    @Test
    void repeatedCancellationDoesNotTouchTheSeat() {
        Booking booking = bookingOfTripLeavingAt(LOCAL_NOW.plusDays(1));
        booking.cancel(NOW.minusSeconds(60));
        booking.getTripSeat().hold("new token", NOW.plusSeconds(60));
        when(bookingRepository.findByReferenceForUpdate("K7MPX2RD")).thenReturn(Optional.of(booking));

        BookingResponse response = bookingService.cancel("K7MPX2RD", CANCELLATION);

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(response.cancelledAt()).isEqualTo(NOW.minusSeconds(60));
        assertThat(booking.getTripSeat().getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(booking.getTripSeat().getHoldToken()).isEqualTo("new token");
    }

    @Test
    void bookingOfATripThatHasLeftCannotBeCancelled() {
        Booking booking = bookingOfTripLeavingAt(LOCAL_NOW);
        when(bookingRepository.findByReferenceForUpdate("K7MPX2RD")).thenReturn(Optional.of(booking));
        when(tripRepository.findWithBusAndRouteById(1L)).thenReturn(Optional.of(booking.getTripSeat().getTrip()));

        assertThatThrownBy(() -> bookingService.cancel("K7MPX2RD", CANCELLATION))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This trip has already left, so the booking can no longer be cancelled");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void historyReturnsTheRequestedPageNewestFirst() {
        Booking booking = bookingOfTripLeavingAt(LOCAL_NOW.plusDays(1));
        Pageable secondPage = PageRequest.of(1, 5, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        when(bookingRepository.existsByReferenceAndEmail("K7MPX2RD", "asha@example.com")).thenReturn(true);
        when(bookingRepository.findByEmail("asha@example.com", secondPage))
                .thenReturn(new PageImpl<>(List.of(booking), secondPage, 6));

        PageResponse<BookingResponse> history = bookingService.history(
                new BookingHistoryRequest("K7MPX2RD", "asha@example.com"), new PageQuery(1, 5));

        assertThat(history).isEqualTo(new PageResponse<>(List.of(BookingResponse.from(booking)), 1, 5, 6, 2));
        verify(bookingRepository).findByEmail("asha@example.com", secondPage);
    }

    @Test
    void historyWithAWrongPairIsNotFound() {
        when(bookingRepository.existsByReferenceAndEmail("K7MPX2RD", "ravi@example.com")).thenReturn(false);

        assertThatThrownBy(() -> bookingService.history(
                new BookingHistoryRequest("K7MPX2RD", "ravi@example.com"), new PageQuery(0, 10)))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("There is no booking with this reference and email");
        verify(bookingRepository, never()).findByEmail(any(), any());
    }

    private static Booking bookingOfTripLeavingAt(LocalDateTime departure) {
        TripSeat seat = seatHeldUntil(NOW, departure);
        seat.book();
        return new Booking("K7MPX2RD", seat, "token", "Asha Rao", "asha@example.com",
                new BigDecimal("850.00"), NOW.minusSeconds(120));
    }

    private static TripSeat seatHeldUntil(Instant expiresAt, LocalDateTime departure) {
        Trip trip = new Trip(new Bus("KA19AB1234", "Coastal Express", 2), new Route("Mangalore", "Bengaluru"),
                departure, departure.plusHours(8), new BigDecimal("850.00"));
        ReflectionTestUtils.setField(trip, "id", 1L);
        TripSeat seat = TripSeat.forTrip(trip).get(0);
        seat.hold("token", expiresAt);
        return seat;
    }
}
