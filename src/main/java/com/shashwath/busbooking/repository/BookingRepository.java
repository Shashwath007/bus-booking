package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.Booking;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByHoldToken(String holdToken);
}
