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
 * <p>Minimal version so area D can pay rewards. Area C adds steps to reproduce, expected vs actual result
 * and the link to the earlier report it duplicates.
 */
@Entity
@DiscriminatorValue("BUG")
public class BugReport extends Report {

    @ManyToOne(fetch = FetchType.LAZY) // nullable column: feedback reports share this table
    @JoinColumn(name = "feature_id")
    private TestFeature feature;

    @Column(length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Severity severity;

    /** For JPA only. */
    protected BugReport() {
    }

    public BugReport(TestFeature feature, User author, String title, Severity severity, LocalDateTime submittedAt) {
        super(feature.getPlaytest(), author, submittedAt);
        this.feature = feature;
        this.title = Objects.requireNonNull(title, "title");
        this.severity = Objects.requireNonNull(severity, "severity");
    }

    /** Only verified or closed bugs earn a reward. Duplicates, rejected and unchecked reports do not. */
    public boolean isConfirmed() {
        return getStatus() == ReportStatus.VERIFIED || getStatus() == ReportStatus.CLOSED;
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
}
