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

import java.time.LocalDate;
import java.util.Objects;

/**
 * A test round for one {@link Build}, with start/end dates and the {@link TestFeature}s to test.
 * Has many {@link PlaytestSession}s, {@link Report}s and {@link Payout}s.
 *
 * <p>Lifecycle: DRAFT (adding features) -> OPEN (features paid for with tokens) -> CLOSED (leftover tokens refunded).
 * {@code tokenCost} is the sum of the feature costs, i.e. what opening the playtest takes from the developer's wallet.
 *
 * <p>TODO (area D): the {@link RewardRule} this playtest uses.
 */
@Entity
public class Playtest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "build_id", nullable = false)
    private Build build;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false)
    private long tokenCost;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PlaytestStatus status;

    /** For JPA only. */
    protected Playtest() {
    }

    /** A new playtest always starts as a DRAFT with no features. The date rule is checked in PlaytestService. */
    public Playtest(Build build, String title, LocalDate startDate, LocalDate endDate) {
        this.build = Objects.requireNonNull(build, "build");
        this.title = Objects.requireNonNull(title, "title");
        this.startDate = Objects.requireNonNull(startDate, "startDate");
        this.endDate = Objects.requireNonNull(endDate, "endDate");
        this.status = PlaytestStatus.DRAFT;
    }

    public boolean isDraft() {
        return status == PlaytestStatus.DRAFT;
    }

    public boolean isOpen() {
        return status == PlaytestStatus.OPEN;
    }

    public boolean isClosed() {
        return status == PlaytestStatus.CLOSED;
    }

    /** Called when a feature is added; the service makes sure this only happens while the playtest is a draft. */
    public void addFeatureCost(long tokens) {
        if (!isDraft()) {
            throw new IllegalStateException("Features can only be added to a draft playtest");
        }
        tokenCost += tokens;
    }

    /** DRAFT -> OPEN. The service pays for the features first. */
    public void open() {
        if (!isDraft()) {
            throw new IllegalStateException("Only a draft playtest can be opened");
        }
        this.status = PlaytestStatus.OPEN;
    }

    public void close() {
        this.status = PlaytestStatus.CLOSED;
    }

    public Long getId() {
        return id;
    }

    public Build getBuild() {
        return build;
    }

    public String getTitle() {
        return title;
    }

    public long getTokenCost() {
        return tokenCost;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public PlaytestStatus getStatus() {
        return status;
    }
}
