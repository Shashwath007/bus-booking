package com.shashwath.busbooking.repository;

import com.shashwath.busbooking.entity.Trip;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TripRepository extends JpaRepository<Trip, Long> {

    @EntityGraph(attributePaths = {"bus", "route"})
    Optional<Trip> findWithBusAndRouteById(Long id);

    // Two trips overlap when each one starts before the other one ends. Back-to-back trips are allowed.
    boolean existsByBusIdAndDepartureTimeBeforeAndArrivalTimeAfter(
            Long busId, LocalDateTime arrivalTime, LocalDateTime departureTime);

    // Everything is loaded in one statement, because extra queries for each trip would slow down long results.
    @Query("""
            select t as trip,
                   (select count(s) from TripSeat s
                    where s.trip = t
                      and (s.status = com.shashwath.busbooking.entity.SeatStatus.FREE
                           or (s.status = com.shashwath.busbooking.entity.SeatStatus.HELD
                               and s.holdExpiresAt <= :currentMoment))) as freeSeats
            from Trip t
            join fetch t.bus
            join fetch t.route r
            where upper(r.origin) = upper(:origin)
              and upper(r.destination) = upper(:destination)
              and t.departureTime >= :dayStart
              and t.departureTime < :dayEnd
              and t.departureTime > :now
            order by t.departureTime, t.id
            """)
    List<TripWithFreeSeats> search(
            String origin, String destination, LocalDateTime dayStart, LocalDateTime dayEnd, LocalDateTime now,
            Instant currentMoment);
}
