package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripRepository extends JpaRepository<Trip, Long> {
}
