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
 * <p>The {@link RewardRule} decides how many tokens a confirmed bug earns. It is stored as its type plus its
 * amounts, and starts as the standard {@link SeverityBountyRule} (200 / 80 / 20).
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RewardRuleType rewardRuleType = RewardRuleType.SEVERITY_BOUNTY;

    /** Only used by the FLAT rule. */
    @Column(nullable = false)
    private long flatReward;

    /** Only used by the SEVERITY_BOUNTY rule. */
    @Column(nullable = false)
    private long criticalReward = SeverityBountyRule.STANDARD_CRITICAL;

    @Column(nullable = false)
    private long majorReward = SeverityBountyRule.STANDARD_MAJOR;

    @Column(nullable = false)
    private long minorReward = SeverityBountyRule.STANDARD_MINOR;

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

    /** The rule as an object, so the payout code does not need to know which rule it is. */
    public RewardRule getRewardRule() {
        if (rewardRuleType == RewardRuleType.FLAT) {
            return new FlatRewardRule(flatReward);
        }
        return new SeverityBountyRule(criticalReward, majorReward, minorReward);
    }

    /** Switches to a flat reward. Creating the rule first checks the amount. */
    public void useFlatReward(long tokensPerBug) {
        FlatRewardRule rule = new FlatRewardRule(tokensPerBug);
        this.rewardRuleType = RewardRuleType.FLAT;
        this.flatReward = rule.getTokensPerBug();
    }

    /** Switches to a bounty per severity. Creating the rule first checks the amounts. */
    public void useSeverityBounty(long critical, long major, long minor) {
        SeverityBountyRule rule = new SeverityBountyRule(critical, major, minor);
        this.rewardRuleType = RewardRuleType.SEVERITY_BOUNTY;
        this.criticalReward = rule.getCritical();
        this.majorReward = rule.getMajor();
        this.minorReward = rule.getMinor();
    }

    public RewardRuleType getRewardRuleType() {
        return rewardRuleType;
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
