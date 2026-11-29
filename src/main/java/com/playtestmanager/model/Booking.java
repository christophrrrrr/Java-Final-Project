package com.playtestmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * A tester's place in one {@link PlaytestSession}.
 *
 * <p>Lifecycle: BOOKED -> CANCELLED (tester cancels before the start), or BOOKED -> ATTENDED / NO_SHOW (the developer
 * records attendance after the start). Only BOOKED can change; the other three are final.
 * A cancelled booking frees its place; ATTENDED and NO_SHOW still count towards the capacity.
 */
@Entity
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private PlaytestSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tester_id", nullable = false)
    private User tester;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    @Column(nullable = false)
    private LocalDateTime bookedAt;

    /** For JPA only. */
    protected Booking() {
    }

    public Booking(PlaytestSession session, User tester, LocalDateTime bookedAt) {
        this.session = Objects.requireNonNull(session, "session");
        this.tester = Objects.requireNonNull(tester, "tester");
        this.bookedAt = Objects.requireNonNull(bookedAt, "bookedAt");
        this.status = BookingStatus.BOOKED;
    }

    public boolean isBooked() {
        return status == BookingStatus.BOOKED;
    }

    public boolean belongsTo(User user) {
        return tester.getId() != null && tester.getId().equals(user.getId());
    }

    public void cancel() {
        changeFromBooked(BookingStatus.CANCELLED);
    }

    public void markAttended() {
        changeFromBooked(BookingStatus.ATTENDED);
    }

    public void markNoShow() {
        changeFromBooked(BookingStatus.NO_SHOW);
    }

    /** The service checks this first and throws a PlaytestException; this is the last safety net. */
    private void changeFromBooked(BookingStatus next) {
        if (!isBooked()) {
            throw new IllegalStateException("Booking " + id + " is " + status + ", not BOOKED");
        }
        this.status = next;
    }

    public Long getId() {
        return id;
    }

    public PlaytestSession getSession() {
        return session;
    }

    public User getTester() {
        return tester;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public LocalDateTime getBookedAt() {
        return bookedAt;
    }
}
