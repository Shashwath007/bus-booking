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
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.Check;

// Every seat of a trip must be exactly one row, because bookings rely on that row.
@Entity
@Table(name = "trip_seats",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_trip_seats_trip_seat_number", columnNames = {"trip_id", "seat_number"}),
                @UniqueConstraint(name = "uk_trip_seats_hold_token", columnNames = "hold_token")
        },
        // The clean-up finds expired holds with it. Without an index, some databases would lock every seat they read.
        indexes = @Index(name = "ix_trip_seats_hold_expires_at", columnList = "hold_expires_at"))
// A hold without a token could not be used, and one without an expiry time would never end.
@Check(name = "ck_trip_seats_hold", constraints = """
        (status = 'HELD' and hold_token is not null and hold_expires_at is not null) \
        or (status <> 'HELD' and hold_token is null and hold_expires_at is null)""")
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

    @Column(name = "hold_token", length = 36)
    private String holdToken;

    @Column(name = "hold_expires_at")
    private Instant holdExpiresAt;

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

    public void hold(String token, Instant expiresAt) {
        this.status = SeatStatus.HELD;
        this.holdToken = token;
        this.holdExpiresAt = expiresAt;
    }

    public void book() {
        this.status = SeatStatus.BOOKED;
        this.holdToken = null;
        this.holdExpiresAt = null;
    }

    public void release() {
        this.status = SeatStatus.FREE;
        this.holdToken = null;
        this.holdExpiresAt = null;
    }

    // An expired hold counts as free at once, so nobody has to wait for a clean-up.
    public SeatStatus statusAt(Instant now) {
        if (status == SeatStatus.HELD && !holdExpiresAt.isAfter(now)) {
            return SeatStatus.FREE;
        }
        return status;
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

    public String getHoldToken() {
        return holdToken;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }
}
