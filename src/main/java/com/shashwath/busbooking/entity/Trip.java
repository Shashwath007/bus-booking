package com.shashwath.busbooking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.hibernate.annotations.Check;

// One bus cannot leave twice at the same time.
@Entity
@Table(name = "trips",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_trips_bus_departure", columnNames = {"bus_id", "departure_time"}),
        // The trip search filters by both columns.
        indexes = @Index(name = "ix_trips_route_departure", columnList = "route_id, departure_time"))
@Check(name = "ck_trips_arrival_after_departure", constraints = "arrival_time > departure_time")
@Check(name = "ck_trips_fare", constraints = "fare > 0")
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bus_id", nullable = false, foreignKey = @ForeignKey(name = "fk_trips_bus"))
    private Bus bus;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "route_id", nullable = false, foreignKey = @ForeignKey(name = "fk_trips_route"))
    private Route route;

    // Local times as printed on the ticket; all routes are in one time zone.
    @Column(name = "departure_time", nullable = false)
    private LocalDateTime departureTime;

    @Column(name = "arrival_time", nullable = false)
    private LocalDateTime arrivalTime;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal fare;

    protected Trip() {
    }

    public Trip(Bus bus, Route route, LocalDateTime departureTime, LocalDateTime arrivalTime, BigDecimal fare) {
        this.bus = bus;
        this.route = route;
        this.departureTime = departureTime;
        this.arrivalTime = arrivalTime;
        this.fare = fare;
    }

    public Long getId() {
        return id;
    }

    public Bus getBus() {
        return bus;
    }

    public Route getRoute() {
        return route;
    }

    public LocalDateTime getDepartureTime() {
        return departureTime;
    }

    public LocalDateTime getArrivalTime() {
        return arrivalTime;
    }

    public BigDecimal getFare() {
        return fare;
    }
}
