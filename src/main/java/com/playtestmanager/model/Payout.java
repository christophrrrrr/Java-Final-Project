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
import jakarta.persistence.OneToOne;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * The reward in tokens that a tester earned for one confirmed bug.
 *
 * <p>Workflow, all done by finance: PENDING (created) -> APPROVED (checked) -> PAID (tokens moved from the
 * feature's pot to the tester's wallet). A bug report can have only one payout, so it is never paid twice.
 */
@Entity
public class Payout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bug_report_id", nullable = false, unique = true)
    private BugReport bugReport;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tester_id", nullable = false)
    private User tester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "feature_id", nullable = false)
    private TestFeature feature;

    @Column(nullable = false)
    private long tokens;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PayoutStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime paidAt;

    /** For JPA only. */
    protected Payout() {
    }

    /** The tester and the feature come from the bug report. */
    public Payout(BugReport bugReport, long tokens, LocalDateTime createdAt) {
        this.bugReport = Objects.requireNonNull(bugReport, "bugReport");
        this.tester = bugReport.getAuthor();
        this.feature = bugReport.getFeature();
        this.tokens = tokens;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.status = PayoutStatus.PENDING;
    }

    /** PENDING -> APPROVED. The service checks the status first; this is the safety net. */
    public void approve() {
        if (status != PayoutStatus.PENDING) {
            throw new IllegalStateException("Only a pending payout can be approved");
        }
        status = PayoutStatus.APPROVED;
    }

    /** APPROVED -> PAID. */
    public void markPaid(LocalDateTime now) {
        if (status != PayoutStatus.APPROVED) {
            throw new IllegalStateException("Only an approved payout can be paid");
        }
        status = PayoutStatus.PAID;
        paidAt = now;
    }

    /** Pending and approved payouts are tokens that will most likely leave the feature's pot soon. */
    public boolean isWaiting() {
        return status != PayoutStatus.PAID;
    }

    public Long getId() {
        return id;
    }

    public BugReport getBugReport() {
        return bugReport;
    }

    public User getTester() {
        return tester;
    }

    public TestFeature getFeature() {
        return feature;
    }

    public long getTokens() {
        return tokens;
    }

    public PayoutStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }
}
