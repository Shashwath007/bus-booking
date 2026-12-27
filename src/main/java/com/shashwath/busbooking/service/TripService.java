package com.shashwath.busbooking.service;

import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.dto.TripResponse;
import com.shashwath.busbooking.dto.TripSearchRequest;
import com.shashwath.busbooking.dto.TripSearchResponse;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.InvalidFieldException;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import java.time.Clock;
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
        if (!request.departureTime().isAfter(LocalDateTime.now(clock))) {
            throw new InvalidFieldException("departureTime", "must be in the future");
        }
        Bus bus = busRepository.findById(request.busId())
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
        LocalDateTime dayStart = request.date().atStartOfDay();
        LocalDateTime dayEnd = request.date().plusDays(1).atStartOfDay();
        return tripRepository.search(request.from(), request.to(), dayStart, dayEnd, LocalDateTime.now(clock))
                .stream()
                .map(TripSearchResponse::from)
                .toList();
    }

    private Trip save(Trip trip) {
        try {
            return tripRepository.saveAndFlush(trip);
        } catch (DataIntegrityViolationException ex) {
            // Two requests at the same moment can both pass the check, and then the unique constraint decides.
            throw new ConflictException(OVERLAP_MESSAGE);
        }
    }
}
