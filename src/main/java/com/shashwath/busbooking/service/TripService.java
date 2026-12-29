package com.shashwath.busbooking.service;

import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.dto.SeatMapResponse;
import com.shashwath.busbooking.dto.SeatResponse;
import com.shashwath.busbooking.dto.TripResponse;
import com.shashwath.busbooking.dto.TripSearchRequest;
import com.shashwath.busbooking.dto.TripSearchResponse;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.InvalidFieldException;
import com.shashwath.busbooking.exception.NotFoundException;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripService {

    private static final String OVERLAP_MESSAGE = "This bus already has a trip at that time";

    private final TripRepository tripRepository;
    private final TripSeatRepository tripSeatRepository;
    private final BusRepository busRepository;
    private final RouteRepository routeRepository;
    private final Clock clock;

    public TripService(TripRepository tripRepository, TripSeatRepository tripSeatRepository,
            BusRepository busRepository, RouteRepository routeRepository, Clock clock) {
        this.tripRepository = tripRepository;
        this.tripSeatRepository = tripSeatRepository;
        this.busRepository = busRepository;
        this.routeRepository = routeRepository;
        this.clock = clock;
    }

    // The trip and its seats are saved in one transaction, so that a trip never exists without all its seats.
    @Transactional
    public TripResponse create(CreateTripRequest request) {
        if (!request.arrivalTime().isAfter(request.departureTime())) {
            throw new InvalidFieldException("arrivalTime", "must be after the departure time");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!request.departureTime().isAfter(now)) {
            throw new InvalidFieldException("departureTime", "must be in the future");
        }
        if (request.departureTime().isAfter(now.plusYears(1))) {
            throw new InvalidFieldException("departureTime", "must be within the next year");
        }
        if (request.arrivalTime().isAfter(request.departureTime().plusDays(3))) {
            throw new InvalidFieldException("arrivalTime", "must be at most 3 days after the departure time");
        }
        // Two requests for one bus take turns, so the second one sees the first trip in the overlap check.
        Bus bus = busRepository.findByIdForUpdate(request.busId())
                .orElseThrow(() -> new InvalidFieldException("busId", "must be the id of an existing bus"));
        Route route = routeRepository.findById(request.routeId())
                .orElseThrow(() -> new InvalidFieldException("routeId", "must be the id of an existing route"));
        if (tripRepository.existsByBusIdAndDepartureTimeBeforeAndArrivalTimeAfter(
                bus.getId(), request.arrivalTime(), request.departureTime())) {
            throw new ConflictException(OVERLAP_MESSAGE);
        }

        Trip trip = save(new Trip(
                bus, route, request.departureTime(), request.arrivalTime(), request.fare().setScale(2)));
        tripSeatRepository.saveAll(TripSeat.forTrip(trip));
        return TripResponse.from(trip);
    }

    @Transactional(readOnly = true)
    public List<TripSearchResponse> search(TripSearchRequest request) {
        Instant currentMoment = clock.instant();
        LocalDateTime now = LocalDateTime.ofInstant(currentMoment, clock.getZone());
        LocalDate today = now.toLocalDate();
        // No trips are planned outside this range, and extreme dates would otherwise break the date calculation.
        if (request.date().isBefore(today) || request.date().isAfter(today.plusYears(1))) {
            return List.of();
        }
        LocalDateTime dayStart = request.date().atStartOfDay();
        LocalDateTime dayEnd = request.date().plusDays(1).atStartOfDay();
        return tripRepository.search(request.from(), request.to(), dayStart, dayEnd, now, currentMoment).stream()
                .map(TripSearchResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public SeatMapResponse seatMap(Long tripId) {
        Instant now = clock.instant();
        Trip trip = tripRepository.findWithBusAndRouteById(tripId)
                .orElseThrow(() -> new NotFoundException("There is no trip with this id"));
        List<SeatResponse> seats = tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(tripId).stream()
                .map(seat -> SeatResponse.from(seat, now))
                .toList();
        return new SeatMapResponse(TripResponse.from(trip), seats);
    }

    private Trip save(Trip trip) {
        try {
            return tripRepository.saveAndFlush(trip);
        } catch (DataIntegrityViolationException ex) {
            // The lock on the bus already makes requests take turns, so the unique constraint is only a safety net.
            throw new ConflictException(OVERLAP_MESSAGE);
        }
    }
}
