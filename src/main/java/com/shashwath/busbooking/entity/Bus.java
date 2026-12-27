package com.shashwath.busbooking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.Check;

@Entity
@Table(name = "buses", uniqueConstraints = @UniqueConstraint(
        name = "uk_buses_registration_number", columnNames = "registration_number"))
// Rejects a mistyped row count before seats are derived from it.
@Check(name = "ck_buses_seat_rows", constraints = "seat_rows between 1 and 15")
public class Bus {

    public static final int SEATS_PER_ROW = 4;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "registration_number", nullable = false, length = 20)
    private String registrationNumber;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "seat_rows", nullable = false)
    private int seatRows;

    protected Bus() {
    }

    public Bus(String registrationNumber, String name, int seatRows) {
        this.registrationNumber = registrationNumber;
        this.name = name;
        this.seatRows = seatRows;
    }

    public Long getId() {
        return id;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getName() {
        return name;
    }

    public int getSeatRows() {
        return seatRows;
    }

    public int getTotalSeats() {
        return seatRows * SEATS_PER_ROW;
    }
}
