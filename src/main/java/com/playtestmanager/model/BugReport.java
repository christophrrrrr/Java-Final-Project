package com.playtestmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * A bug, with its {@link Severity} and the {@link TestFeature} it was found in.
 * Its reward is paid from that feature's pot.
 *
 * <p>Has the steps to reproduce, the expected and actual result, and, once it is marked as a duplicate,
 * the earlier report it duplicates.
 *
 * <p>Columns are nullable in the database because feedback reports share the table.
 */
@Entity
@DiscriminatorValue("BUG")
public class BugReport extends Report {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feature_id")
    private TestFeature feature;

    @Column(length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Severity severity;

    @Column(length = 2000)
    private String stepsToReproduce;

    @Column(length = 500)
    private String expectedResult;

    @Column(length = 500)
    private String actualResult;

    /** The original report when this one is a DUPLICATE. Always the earliest report of the bug. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "duplicate_of_id")
    private BugReport duplicateOf;

    /** For JPA only. */
    protected BugReport() {
    }

    /** A bug with only a title, as payouts and their tests use it. */
    public BugReport(TestFeature feature, User author, String title, Severity severity, LocalDateTime submittedAt) {
        super(feature.getPlaytest(), author, submittedAt);
        this.feature = feature;
        this.title = Objects.requireNonNull(title, "title");
        this.severity = Objects.requireNonNull(severity, "severity");
    }

    /** A bug as a tester submits it. */
    public BugReport(TestFeature feature, User author, String title, Severity severity, String stepsToReproduce,
                     String expectedResult, String actualResult, LocalDateTime submittedAt) {
        this(feature, author, title, severity, submittedAt);
        this.stepsToReproduce = Objects.requireNonNull(stepsToReproduce, "stepsToReproduce");
        this.expectedResult = Objects.requireNonNull(expectedResult, "expectedResult");
        this.actualResult = Objects.requireNonNull(actualResult, "actualResult");
    }

    /**
     * Only real bugs earn a reward: VERIFIED, and the steps after it (FIXED, CLOSED).
     * Duplicates, rejected and unchecked reports do not.
     */
    public boolean isConfirmed() {
        ReportStatus status = getStatus();
        return status == ReportStatus.VERIFIED || status == ReportStatus.FIXED || status == ReportStatus.CLOSED;
    }

    /**
     * Marks this bug as a duplicate of {@code original}. The service checks that the original is the earlier
     * report; the status change itself follows the workflow (only from IN_TRIAGE).
     */
    public void markDuplicateOf(BugReport original) {
        Objects.requireNonNull(original, "original");
        if (original == this) {
            throw new IllegalArgumentException("A report cannot duplicate itself");
        }
        changeStatus(ReportStatus.DUPLICATE);
        this.duplicateOf = original;
    }

    /**
     * Moves an existing duplicate to a new original, when its old original became a duplicate itself.
     * The status stays DUPLICATE, so no workflow step is taken.
     */
    public void repointDuplicateTo(BugReport newOriginal) {
        Objects.requireNonNull(newOriginal, "newOriginal");
        if (getStatus() != ReportStatus.DUPLICATE) {
            throw new IllegalStateException("Only a duplicate can be moved to another original");
        }
        if (newOriginal == this) {
            throw new IllegalArgumentException("A report cannot duplicate itself");
        }
        this.duplicateOf = newOriginal;
    }

    /** The QA lead corrects the severity during triage. The service checks when this is allowed. */
    public void changeSeverity(Severity newSeverity) {
        this.severity = Objects.requireNonNull(newSeverity, "severity");
    }

    /** True if this report was submitted before {@code other}. Same time: the lower id came first. */
    public boolean isEarlierThan(BugReport other) {
        int byTime = getSubmittedAt().compareTo(other.getSubmittedAt());
        if (byTime != 0) {
            return byTime < 0;
        }
        return getId() != null && other.getId() != null && getId() < other.getId();
    }

    @Override
    public String getType() {
        return "BUG";
    }

    public TestFeature getFeature() {
        return feature;
    }

    public String getTitle() {
        return title;
    }

    public Severity getSeverity() {
        return severity;
    }

    public String getStepsToReproduce() {
        return stepsToReproduce;
    }

    public String getExpectedResult() {
        return expectedResult;
    }

    public String getActualResult() {
        return actualResult;
    }

    public BugReport getDuplicateOf() {
        return duplicateOf;
    }
}
