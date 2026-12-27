package com.shashwath.busbooking.service;

import com.shashwath.busbooking.dto.CreateRouteRequest;
import com.shashwath.busbooking.dto.RouteResponse;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.InvalidFieldException;
import com.shashwath.busbooking.repository.RouteRepository;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RouteService {

    private static final String DUPLICATE_MESSAGE = "This route already exists";

    private final RouteRepository routeRepository;

    public RouteService(RouteRepository routeRepository) {
        this.routeRepository = routeRepository;
    }

    @Transactional
    public RouteResponse create(CreateRouteRequest request) {
        // The database constraints compare exact text, so different spellings are caught here.
        if (request.origin().equalsIgnoreCase(request.destination())) {
            throw new InvalidFieldException("destination", "must be different from the origin");
        }
        if (routeRepository.existsByOriginIgnoreCaseAndDestinationIgnoreCase(
                request.origin(), request.destination())) {
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
        Route route = new Route(request.origin(), request.destination());
        try {
            return RouteResponse.from(routeRepository.saveAndFlush(route));
        } catch (DataIntegrityViolationException ex) {
            // Two requests at the same moment can both pass the check, and then the unique constraint decides.
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
    }

    @Transactional(readOnly = true)
    public List<RouteResponse> list() {
        return routeRepository.findAll(Sort.by("origin", "destination")).stream()
                .map(RouteResponse::from)
                .toList();
    }
}
