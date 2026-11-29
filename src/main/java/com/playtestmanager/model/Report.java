package com.playtestmanager.model;

import com.playtestmanager.exception.InvalidStatusTransitionException;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Common part of everything a tester submits for a {@link Playtest}: author, status, submitted time.
 * Each report type is a subclass with its own fields, all saved in one "report" table.
 *
 * <p>This is the inheritance example: {@link BugReport} and {@link FeedbackReport} share the author, the status
 * and the triage workflow, and add their own fields. The allowed status changes are defined in
 * {@link ReportStatus#nextStatuses()}.
 */
@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "report_type")
public abstract class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "playtest_id", nullable = false)
    private Playtest playtest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status;

    @Column(nullable = false)
    private LocalDateTime submittedAt;

    /** For JPA only. */
    protected Report() {
    }

    /** A new report always starts as NEW. */
    protected Report(Playtest playtest, User author, LocalDateTime submittedAt) {
        this.playtest = Objects.requireNonNull(playtest, "playtest");
        this.author = Objects.requireNonNull(author, "author");
        this.submittedAt = Objects.requireNonNull(submittedAt, "submittedAt");
        this.status = ReportStatus.NEW;
    }

    /**
     * Moves the report one step in the triage workflow.
     *
     * @throws InvalidStatusTransitionException if the workflow does not allow going from the current status to
     *                                          {@code next}, e.g. NEW -> CLOSED
     */
    public void changeStatus(ReportStatus next) {
        Objects.requireNonNull(next, "status");
        if (!status.canMoveTo(next)) {
            throw new InvalidStatusTransitionException(status, next);
        }
        this.status = next;
    }

    /** "BUG" or "FEEDBACK", the same value as the report_type column. */
    public abstract String getType();

    public Long getId() {
        return id;
    }

    public Playtest getPlaytest() {
        return playtest;
    }

    public User getAuthor() {
        return author;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }
}
