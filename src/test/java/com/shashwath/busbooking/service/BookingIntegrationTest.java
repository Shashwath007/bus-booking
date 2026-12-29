package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.dto.BookingHistoryRequest;
import com.shashwath.busbooking.dto.BookingResponse;
import com.shashwath.busbooking.dto.CancelBookingRequest;
import com.shashwath.busbooking.dto.CreateBookingRequest;
import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.dto.PageQuery;
import com.shashwath.busbooking.dto.PageResponse;
import com.shashwath.busbooking.entity.BookingStatus;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// Not transactional, so that the test sees what the services really committed.
@SpringBootTest
class BookingIntegrationTest {

    @Autowired
    private BookingService bookingService;

    @Autowired
    private SeatHoldService seatHoldService;

    @Autowired
    private TripService tripService;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private BusRepository busRepository;

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private Bus bus;
    private Route route;
    private Long tripId;

    @BeforeEach
    void createTrip() {
        bus = busRepository.save(new Bus("KA19AB1234", "Coastal Express", 2));
        route = routeRepository.save(new Route("Mangalore", "Bengaluru"));
        LocalDateTime departure = LocalDateTime.now(clock).plusDays(30);
        tripId = tripService.create(new CreateTripRequest(
                bus.getId(), route.getId(), departure, departure.plusHours(8), new BigDecimal("850"))).id();
    }

    @AfterEach
    void deleteOwnData() {
        if (tripId != null) {
            jdbcTemplate.update(
                    "delete from bookings where trip_seat_id in (select id from trip_seats where trip_id = ?)", tripId);
            tripSeatRepository.deleteAll(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId));
            tripRepository.deleteById(tripId);
        }
        busRepository.delete(bus);
        routeRepository.delete(route);
    }

    @Test
    void confirmedSeatIsBookedAndCannotBeHeldAgain() {
        BookingResponse booking = bookingService.confirm(requestForNewHold());

        TripSeat seat = tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId).get(0);
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.BOOKED);
        assertThat(seat.getHoldToken()).isNull();
        assertThat(storedReferences()).containsExactly(booking.reference());
        assertThatThrownBy(() -> seatHoldService.hold(tripId, "1A"))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This seat is already booked");
    }

    @Test
    void confirmingTwiceReturnsTheSameBooking() {
        CreateBookingRequest request = requestForNewHold();

        BookingResponse first = bookingService.confirm(request);
        BookingResponse second = bookingService.confirm(request);

        assertThat(second.reference()).isEqualTo(first.reference());
        assertThat(storedReferences()).containsExactly(first.reference());
    }

    @Test
    void cancelledSeatCanBeBookedBySomeoneElse() {
        BookingResponse first = bookingService.confirm(requestForNewHold());

        bookingService.cancel(first.reference(), new CancelBookingRequest("asha@example.com"));

        assertThat(storedStatusOfSeat1A()).isEqualTo(SeatStatus.FREE);
        BookingResponse second = bookSeatForRavi();
        assertThat(storedBookings()).containsExactlyInAnyOrder(
                first.reference() + " CANCELLED", second.reference() + " CONFIRMED");
    }

    @Test
    void repeatedCancellationDoesNotAffectTheNextBooking() {
        BookingResponse first = bookingService.confirm(requestForNewHold());
        bookingService.cancel(first.reference(), new CancelBookingRequest("asha@example.com"));
        BookingResponse second = bookSeatForRavi();

        bookingService.cancel(first.reference(), new CancelBookingRequest("asha@example.com"));

        assertThat(storedStatusOfSeat1A()).isEqualTo(SeatStatus.BOOKED);
        assertThat(storedBookings()).containsExactlyInAnyOrder(
                first.reference() + " CANCELLED", second.reference() + " CONFIRMED");
    }

    @Test
    void historyHoldsOnlyTheBookingsOfThePassenger() {
        BookingResponse first = bookSeat("1A", "Asha Rao", "asha@example.com");
        BookingResponse second = bookSeat("1B", "Asha Rao", "asha@example.com");
        bookSeat("1C", "Ravi Kumar", "ravi@example.com");
        bookingService.cancel(first.reference(), new CancelBookingRequest("asha@example.com"));

        PageResponse<BookingResponse> history = bookingService.history(
                new BookingHistoryRequest(second.reference(), "asha@example.com"), new PageQuery(0, 10));

        assertThat(history.totalElements()).isEqualTo(2);
        assertThat(history.content()).extracting(BookingResponse::reference)
                .containsExactly(second.reference(), first.reference());
        assertThat(history.content()).extracting(BookingResponse::status)
                .containsExactly(BookingStatus.CONFIRMED, BookingStatus.CANCELLED);
    }

    private BookingResponse bookSeat(String seatNumber, String passengerName, String email) {
        String holdToken = seatHoldService.hold(tripId, seatNumber).holdToken();
        return bookingService.confirm(new CreateBookingRequest(holdToken, passengerName, email));
    }

    private BookingResponse bookSeatForRavi() {
        String holdToken = seatHoldService.hold(tripId, "1A").holdToken();
        return bookingService.confirm(new CreateBookingRequest(holdToken, "Ravi Kumar", "ravi@example.com"));
    }

    private SeatStatus storedStatusOfSeat1A() {
        return tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId).get(0).getStatus();
    }

    private List<String> storedBookings() {
        return jdbcTemplate.queryForList("""
                select b.reference || ' ' || b.status from bookings b
                join trip_seats s on s.id = b.trip_seat_id
                where s.trip_id = ?""", String.class, tripId);
    }

    private CreateBookingRequest requestForNewHold() {
        String holdToken = seatHoldService.hold(tripId, "1A").holdToken();
        return new CreateBookingRequest(holdToken, "Asha Rao", "asha@example.com");
    }

    private List<String> storedReferences() {
        return jdbcTemplate.queryForList("""
                select b.reference from bookings b
                join trip_seats s on s.id = b.trip_seat_id
                where s.trip_id = ?""", String.class, tripId);
    }
}
