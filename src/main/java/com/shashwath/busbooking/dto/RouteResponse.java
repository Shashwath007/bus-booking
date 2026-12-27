package com.shashwath.busbooking.dto;

import com.shashwath.busbooking.entity.Route;

public record RouteResponse(Long id, String origin, String destination) {

    public static RouteResponse from(Route route) {
        return new RouteResponse(route.getId(), route.getOrigin(), route.getDestination());
    }
}
