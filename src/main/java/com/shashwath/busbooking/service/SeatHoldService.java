package com.shashwath.busbooking.service;

import com.shashwath.busbooking.dto.SeatHoldResponse;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.NotFoundException;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeatHoldService {

    private final TripRepository tripRepository;
    private final TripSeatRepository tripSeatRepository;
    private final Clock clock;
    private final Duration holdDuration;

    public SeatHoldService(TripRepository tripRepository, TripSeatRepository tripSeatRepository, Clock clock,
            @Value("${app.hold-duration}") Duration holdDuration) {
        this.tripRepository = tripRepository;
        this.tripSeatRepository = tripSeatRepository;
        this.clock = clock;
        this.holdDuration = holdDuration;
    }

    @Transactional
    public SeatHoldResponse hold(Long tripId, String seatNumber) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new NotFoundException("There is no trip with this id"));
        if (!trip.getDepartureTime().isAfter(LocalDateTime.now(clock))) {
            throw new ConflictException("This trip has already left");
        }
        TripSeat seat = lockSeat(tripId, seatNumber);

        // Read only now, because another hold can expire while this request waits for the lock.
        Instant now = clock.instant();
        switch (seat.statusAt(now)) {
            case HELD -> throw new ConflictException("Someone else is holding this seat right now");
            case BOOKED -> throw new ConflictException("This seat is already booked");
            case FREE -> seat.hold(
                    UUID.randomUUID().toString(), now.plus(holdDuration).truncatedTo(ChronoUnit.SECONDS));
        }
        return new SeatHoldResponse(tripId, seat.getSeatNumber(), seat.getHoldToken(), seat.getHoldExpiresAt());
    }

    @Transactional
    public void release(Long tripId, String seatNumber, String holdToken) {
        TripSeat seat = lockSeat(tripId, seatNumber);
        // The caller only needs the hold to be gone, and a wrong token must not reveal anything.
        if (holdToken.equals(seat.getHoldToken())) {
            seat.release();
        }
    }

    @Transactional
    public int releaseExpiredHolds() {
        return tripSeatRepository.releaseExpiredHolds(clock.instant());
    }

    private TripSeat lockSeat(Long tripId, String seatNumber) {
        return tripSeatRepository
                .findByTripIdAndSeatNumberForUpdate(tripId, seatNumber.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new NotFoundException("There is no seat with this number on this trip"));
    }
}
