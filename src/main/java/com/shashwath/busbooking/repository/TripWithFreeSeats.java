package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.Trip;

public interface TripWithFreeSeats {

    Trip getTrip();

    long getFreeSeats();
}
