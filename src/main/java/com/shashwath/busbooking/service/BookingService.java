package com.shashwath.busbooking.service;

import com.shashwath.busbooking.dto.BookingResponse;
import com.shashwath.busbooking.dto.CreateBookingRequest;
import com.shashwath.busbooking.entity.Booking;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.repository.BookingRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private static final String HOLD_ENDED_MESSAGE = "Your hold has ended. Please choose a seat again.";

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
}
