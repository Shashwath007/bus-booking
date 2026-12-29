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
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.Check;

@Entity
@Table(name = "bookings",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_bookings_reference", columnNames = "reference"),
                // One hold can lead to only one booking, even if a confirmation is sent twice.
                @UniqueConstraint(name = "uk_bookings_hold_token", columnNames = "hold_token")
        },
        // The booking history filters by the first column and sorts by the second.
        indexes = @Index(name = "ix_bookings_email_created_at", columnList = "email, created_at"))
@Check(name = "ck_bookings_cancelled", constraints = """
        (status = 'CANCELLED' and cancelled_at is not null) \
        or (status <> 'CANCELLED' and cancelled_at is null)""")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 8)
    private String reference;

    // Not one-to-one, because a seat can be booked again after a cancellation.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_seat_id", nullable = false, foreignKey = @ForeignKey(name = "fk_bookings_trip_seat"))
    private TripSeat tripSeat;

    @Column(name = "hold_token", nullable = false, length = 36)
    private String holdToken;

    @Column(name = "passenger_name", nullable = false, length = 100)
    private String passengerName;

    @Column(nullable = false, length = 254)
    private String email;

    // The price at the time of booking, because the fare of the trip can change later.
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal fare;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected Booking() {
    }

    public Booking(String reference, TripSeat tripSeat, String holdToken, String passengerName, String email,
            BigDecimal fare, Instant createdAt) {
        this.reference = reference;
        this.tripSeat = tripSeat;
        this.holdToken = holdToken;
        this.passengerName = passengerName;
        this.email = email;
        this.fare = fare;
        this.status = BookingStatus.CONFIRMED;
        this.createdAt = createdAt;
    }

    public void cancel(Instant now) {
        this.status = BookingStatus.CANCELLED;
        this.cancelledAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public TripSeat getTripSeat() {
        return tripSeat;
    }

    public String getHoldToken() {
        return holdToken;
    }

    public String getPassengerName() {
        return passengerName;
    }

    public String getEmail() {
        return email;
    }

    public BigDecimal getFare() {
        return fare;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }
}
