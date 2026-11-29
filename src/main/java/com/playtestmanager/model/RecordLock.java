package com.playtestmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Who is currently triaging a {@link Report}, since when, and when the lock expires.
 *
 * <p>There is at most one lock row per report: {@code report_id} is unique, so the database itself refuses a
 * second lock even if two requests arrive at the same moment. An expired lock row is taken over by the next user
 * instead of adding a new row.
 */
@Entity
public class RecordLock {

    /** How long a lock lasts after the holder's last triage action. */
    public static final Duration DURATION = Duration.ofMinutes(15);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "report_id", nullable = false, unique = true)
    private Report report;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "holder_id", nullable = false)
    private User holder;

    @Column(nullable = false)
    private LocalDateTime lockedAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    /** For JPA only. */
    protected RecordLock() {
    }

    public RecordLock(Report report, User holder, LocalDateTime now) {
        this.report = Objects.requireNonNull(report, "report");
        hand(holder, now);
    }

    /** True until {@link #DURATION} after the last renewal. At exactly {@code expiresAt} the lock is gone. */
    public boolean isActiveAt(LocalDateTime now) {
        return now.isBefore(expiresAt);
    }

    public boolean isHeldBy(User user) {
        return holder.getId().equals(user.getId());
    }

    /** Gives the lock to {@code newHolder} (or renews it for the same holder) for another {@link #DURATION}. */
    public void hand(User newHolder, LocalDateTime now) {
        Objects.requireNonNull(now, "now");
        this.holder = Objects.requireNonNull(newHolder, "holder");
        this.lockedAt = now;
        this.expiresAt = now.plus(DURATION);
    }

    public Long getId() {
        return id;
    }

    public Report getReport() {
        return report;
    }

    public User getHolder() {
        return holder;
    }

    public LocalDateTime getLockedAt() {
        return lockedAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }
}
