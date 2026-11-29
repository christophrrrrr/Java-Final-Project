package com.playtestmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Who changed a severity, status, budget, reward rule or payout, when, and from what to what.
 *
 * <p>Entries are only ever added, never changed or deleted: there are no setters. The record is identified by
 * its type and id instead of a foreign key, so one table can hold entries for reports, playtests and payouts.
 * Old and new values are stored as text, e.g. {@code MAJOR -> CRITICAL} or {@code 800 -> 1100}.
 */
@Entity
@Table(indexes = @Index(name = "idx_audit_record", columnList = "recordType, recordId"))
public class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuditRecordType recordType;

    @Column(nullable = false)
    private Long recordId;

    /** What changed, e.g. "severity", "status", "budget", "rewardRule". */
    @Column(nullable = false, length = 40)
    private String field;

    @Column(length = 200)
    private String oldValue;

    @Column(length = 200)
    private String newValue;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by_id", nullable = false)
    private User changedBy;

    @Column(nullable = false)
    private LocalDateTime changedAt;

    /** For JPA only. */
    protected AuditEntry() {
    }

    public AuditEntry(AuditRecordType recordType, Long recordId, String field, String oldValue, String newValue,
                      User changedBy, LocalDateTime changedAt) {
        this.recordType = Objects.requireNonNull(recordType, "recordType");
        this.recordId = Objects.requireNonNull(recordId, "recordId");
        this.field = Objects.requireNonNull(field, "field");
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.changedBy = Objects.requireNonNull(changedBy, "changedBy");
        this.changedAt = Objects.requireNonNull(changedAt, "changedAt");
    }

    public Long getId() {
        return id;
    }

    public AuditRecordType getRecordType() {
        return recordType;
    }

    public Long getRecordId() {
        return recordId;
    }

    public String getField() {
        return field;
    }

    public String getOldValue() {
        return oldValue;
    }

    public String getNewValue() {
        return newValue;
    }

    public User getChangedBy() {
        return changedBy;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
