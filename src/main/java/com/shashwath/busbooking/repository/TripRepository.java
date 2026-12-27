package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.Trip;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripRepository extends JpaRepository<Trip, Long> {

    // Two trips overlap when each one starts before the other one ends. Back-to-back trips are allowed.
    boolean existsByBusIdAndDepartureTimeBeforeAndArrivalTimeAfter(
            Long busId, LocalDateTime arrivalTime, LocalDateTime departureTime);
}
