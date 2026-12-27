package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.Bus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusRepository extends JpaRepository<Bus, Long> {

    boolean existsByRegistrationNumber(String registrationNumber);
}
