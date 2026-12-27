package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.TripSeat;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TripSeatRepository extends JpaRepository<TripSeat, Long> {

    // The row comes first, because text order alone would put 10A before 2A.
    List<TripSeat> findByTripIdOrderBySeatRowAscSeatNumberAsc(Long tripId);

    // Written out, because the query derived from the method name would join the trips table.
    @Query("select s from TripSeat s where s.trip.id = :tripId and s.seatNumber = :seatNumber")
    Optional<TripSeat> findByTripIdAndSeatNumber(Long tripId, String seatNumber);
}
