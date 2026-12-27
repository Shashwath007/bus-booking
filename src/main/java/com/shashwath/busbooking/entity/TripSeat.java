package com.shashwath.busbooking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.ArrayList;
import java.util.List;

// Every seat of a trip must be exactly one row, because bookings rely on that row.
@Entity
@Table(name = "trip_seats", uniqueConstraints = @UniqueConstraint(
        name = "uk_trip_seats_trip_seat_number", columnNames = {"trip_id", "seat_number"}))
public class TripSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false, foreignKey = @ForeignKey(name = "fk_trip_seats_trip"))
    private Trip trip;

    @Column(name = "seat_row", nullable = false)
    private int seatRow;

    @Column(name = "seat_number", nullable = false, length = 3)
    private String seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SeatStatus status;

    protected TripSeat() {
    }

    private TripSeat(Trip trip, int seatRow, String seatNumber) {
        this.trip = trip;
        this.seatRow = seatRow;
        this.seatNumber = seatNumber;
        this.status = SeatStatus.FREE;
    }

    public static List<TripSeat> forTrip(Trip trip) {
        List<TripSeat> seats = new ArrayList<>();
        for (int row = 1; row <= trip.getBus().getSeatRows(); row++) {
            for (int position = 0; position < Bus.SEATS_PER_ROW; position++) {
                char letter = (char) ('A' + position);
                seats.add(new TripSeat(trip, row, row + String.valueOf(letter)));
            }
        }
        return seats;
    }

    public Long getId() {
        return id;
    }

    public Trip getTrip() {
        return trip;
    }

    public int getSeatRow() {
        return seatRow;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public SeatStatus getStatus() {
        return status;
    }
}
