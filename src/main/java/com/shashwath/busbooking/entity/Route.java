package com.shashwath.busbooking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.Check;

// The unique constraint covers one direction only, because the return journey is a route of its own.
@Entity
@Table(name = "routes", uniqueConstraints = @UniqueConstraint(
        name = "uk_routes_origin_destination", columnNames = {"origin", "destination"}))
@Check(name = "ck_routes_different_cities", constraints = "origin <> destination")
public class Route {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String origin;

    @Column(nullable = false, length = 100)
    private String destination;

    protected Route() {
    }

    public Route(String origin, String destination) {
        this.origin = origin;
        this.destination = destination;
    }

    public Long getId() {
        return id;
    }

    public String getOrigin() {
        return origin;
    }

    public String getDestination() {
        return destination;
    }
}
