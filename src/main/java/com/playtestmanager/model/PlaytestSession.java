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
 * A time slot to play a {@link Playtest}, with a start time, duration, capacity and required platform.
 * Testers take a place in it with a {@link Booking}.
 *
 * <p>A session runs from {@code startTime} up to (not including) {@link #endTime()}, so a session that ends at 11:00
 * and one that starts at 11:00 touch but don't overlap.
 */
@Entity
public class PlaytestSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "playtest_id", nullable = false)
    private Playtest playtest;

    @Column(nullable = false)
    private LocalDateTime startTime;

    @Column(nullable = false)
    private int durationMinutes;

    @Column(nullable = false)
    private int capacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Platform platform;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status;

    /** For JPA only. */
    protected PlaytestSession() {
    }

    /** A new session is SCHEDULED. The time and capacity rules are checked in SessionService and the request. */
    public PlaytestSession(Playtest playtest, LocalDateTime startTime, int durationMinutes, int capacity,
                           Platform platform) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("durationMinutes must be positive");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.playtest = Objects.requireNonNull(playtest, "playtest");
        this.startTime = Objects.requireNonNull(startTime, "startTime");
        this.platform = Objects.requireNonNull(platform, "platform");
        this.durationMinutes = durationMinutes;
        this.capacity = capacity;
        this.status = SessionStatus.SCHEDULED;
    }

    public LocalDateTime endTime() {
        return startTime.plusMinutes(durationMinutes);
    }

    /** True if the two sessions share at least one minute. Touching (one ends when the other starts) is fine. */
    public boolean overlaps(PlaytestSession other) {
        return startTime.isBefore(other.endTime()) && other.startTime.isBefore(endTime());
    }

    public boolean hasStartedAt(LocalDateTime now) {
        return !now.isBefore(startTime);
    }

    public boolean isScheduled() {
        return status == SessionStatus.SCHEDULED;
    }

    public Long getId() {
        return id;
    }

    public Playtest getPlaytest() {
        return playtest;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public int getCapacity() {
        return capacity;
    }

    public Platform getPlatform() {
        return platform;
    }

    public SessionStatus getStatus() {
        return status;
    }
}
