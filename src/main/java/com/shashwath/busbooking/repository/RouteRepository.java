package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.Route;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RouteRepository extends JpaRepository<Route, Long> {

    boolean existsByOriginIgnoreCaseAndDestinationIgnoreCase(String origin, String destination);
}
