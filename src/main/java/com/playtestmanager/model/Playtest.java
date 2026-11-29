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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * A test round for one {@link Build}, with a reward budget and start/end dates.
 * Has many {@link PlaytestSession}s, {@link Report}s and {@link Payout}s.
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

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal budget;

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

    /** A new playtest always starts OPEN. The date and budget rules are checked in PlaytestService. */
    public Playtest(Build build, String title, BigDecimal budget, LocalDate startDate, LocalDate endDate) {
        this.build = Objects.requireNonNull(build, "build");
        this.title = Objects.requireNonNull(title, "title");
        this.budget = Objects.requireNonNull(budget, "budget");
        this.startDate = Objects.requireNonNull(startDate, "startDate");
        this.endDate = Objects.requireNonNull(endDate, "endDate");
        this.status = PlaytestStatus.OPEN;
    }

    public boolean isOpen() {
        return status == PlaytestStatus.OPEN;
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

    public BigDecimal getBudget() {
        return budget;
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
