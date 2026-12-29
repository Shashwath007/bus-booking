package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.TripSeat;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TripSeatRepository extends JpaRepository<TripSeat, Long> {

    // The row comes first, because text order alone would put 10A before 2A.
    List<TripSeat> findByTripIdOrderBySeatRowAscSeatNumberAsc(Long tripId);

    // Without the lock, two requests could both read the seat as free.
    // The query is written out, because a join would also lock the trip.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from TripSeat s where s.trip.id = :tripId and s.seatNumber = :seatNumber")
    Optional<TripSeat> findByTripIdAndSeatNumberForUpdate(Long tripId, String seatNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from TripSeat s where s.holdToken = :holdToken")
    Optional<TripSeat> findByHoldTokenForUpdate(String holdToken);

    // One statement, so that the database checks each row again after waiting for its lock
    // and never frees a seat that has just been booked.
    @Modifying
    @Query("""
            update TripSeat s
            set s.status = com.shashwath.busbooking.entity.SeatStatus.FREE,
                s.holdToken = null,
                s.holdExpiresAt = null
            where s.status = com.shashwath.busbooking.entity.SeatStatus.HELD
              and s.holdExpiresAt <= :now""")
    int releaseExpiredHolds(Instant now);
}
