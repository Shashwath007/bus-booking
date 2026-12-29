package com.shashwath.busbooking.service;

import com.shashwath.busbooking.dto.BookingHistoryRequest;
import com.shashwath.busbooking.dto.BookingResponse;
import com.shashwath.busbooking.dto.CancelBookingRequest;
import com.shashwath.busbooking.dto.CreateBookingRequest;
import com.shashwath.busbooking.dto.PageQuery;
import com.shashwath.busbooking.dto.PageResponse;
import com.shashwath.busbooking.entity.Booking;
import com.shashwath.busbooking.entity.BookingStatus;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.NotFoundException;
import com.shashwath.busbooking.repository.BookingRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private static final String HOLD_ENDED_MESSAGE = "Your hold has ended. Please choose a seat again.";
    private static final String NOT_FOUND_MESSAGE = "There is no booking with this reference and email";

    private final BookingRepository bookingRepository;
    private final TripSeatRepository tripSeatRepository;
    private final TripRepository tripRepository;
    private final BookingReferenceGenerator referenceGenerator;
    private final Clock clock;

    public BookingService(BookingRepository bookingRepository, TripSeatRepository tripSeatRepository,
            TripRepository tripRepository, BookingReferenceGenerator referenceGenerator, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.tripSeatRepository = tripSeatRepository;
        this.tripRepository = tripRepository;
        this.referenceGenerator = referenceGenerator;
        this.clock = clock;
    }

    @Transactional
    public BookingResponse confirm(CreateBookingRequest request) {
        Optional<TripSeat> heldSeat = tripSeatRepository.findByHoldTokenForUpdate(request.holdToken());
        if (heldSeat.isEmpty()) {
            // A repeated request gets the booking it already made. The lookup comes after the lock,
            // so that a request that had to wait sees the finished booking.
            return bookingRepository.findByHoldToken(request.holdToken())
                    .map(BookingResponse::from)
                    .orElseThrow(() -> new ConflictException(HOLD_ENDED_MESSAGE));
        }

        TripSeat seat = heldSeat.get();
        Instant now = clock.instant();
        if (seat.statusAt(now) != SeatStatus.HELD) {
            throw new ConflictException(HOLD_ENDED_MESSAGE);
        }
        Trip trip = tripRepository.findWithBusAndRouteById(seat.getTrip().getId()).orElseThrow();
        if (!trip.getDepartureTime().isAfter(LocalDateTime.ofInstant(now, clock.getZone()))) {
            throw new ConflictException("This trip has already left");
        }

        Booking booking = bookingRepository.save(new Booking(
                referenceGenerator.next(), seat, request.holdToken(), request.passengerName(), request.email(),
                trip.getFare(), now.truncatedTo(ChronoUnit.SECONDS)));
        seat.book();
        return BookingResponse.from(booking);
    }

    @Transactional
    public BookingResponse cancel(String reference, CancelBookingRequest request) {
        // The message is the same in both cases, so that nobody can find out which references exist.
        Booking booking = bookingRepository.findByReferenceForUpdate(reference.toUpperCase(Locale.ROOT))
                .filter(found -> found.getEmail().equals(request.email()))
                .orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
        // The seat of a cancelled booking may belong to someone else by now.
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return BookingResponse.from(booking);
        }

        Instant now = clock.instant();
        TripSeat seat = booking.getTripSeat();
        Trip trip = tripRepository.findWithBusAndRouteById(seat.getTrip().getId()).orElseThrow();
        if (!trip.getDepartureTime().isAfter(LocalDateTime.ofInstant(now, clock.getZone()))) {
            throw new ConflictException("This trip has already left, so the booking can no longer be cancelled");
        }

        booking.cancel(now.truncatedTo(ChronoUnit.SECONDS));
        // Only the cancellation of its own booking frees a booked seat, so the lock on the booking is enough.
        seat.release();
        return BookingResponse.from(booking);
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> history(BookingHistoryRequest request, PageQuery query) {
        // An email alone is not enough, because the list contains references,
        // and with them anyone could cancel the bookings.
        if (!bookingRepository.existsByReferenceAndEmail(request.reference(), request.email())) {
            throw new NotFoundException(NOT_FOUND_MESSAGE);
        }
        // The id decides when two bookings were made in the same second.
        Sort newestFirst = Sort.by("createdAt", "id").descending();
        return PageResponse.from(bookingRepository
                .findByEmail(request.email(), PageRequest.of(query.page(), query.size(), newestFirst))
                .map(BookingResponse::from));
    }
}
