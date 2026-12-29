package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.Booking;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByHoldToken(String holdToken);

    // Without the lock, a second cancellation could work with an old state
    // and free a seat that someone else has booked since.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.reference = :reference")
    Optional<Booking> findByReferenceForUpdate(String reference);

    boolean existsByReferenceAndEmail(String reference, String email);

    // Everything that a response shows is loaded together, so that a page of bookings needs only one statement.
    @EntityGraph(attributePaths = {"tripSeat.trip.bus", "tripSeat.trip.route"})
    Page<Booking> findByEmail(String email, Pageable pageable);
}
