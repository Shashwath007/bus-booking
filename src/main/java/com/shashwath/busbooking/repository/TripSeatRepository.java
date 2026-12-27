package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.TripSeat;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripSeatRepository extends JpaRepository<TripSeat, Long> {

    // The row comes first, because text order alone would put 10A before 2A.
    List<TripSeat> findByTripIdOrderBySeatRowAscSeatNumberAsc(Long tripId);
}
