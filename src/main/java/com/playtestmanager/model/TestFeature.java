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

import java.util.Objects;

/**
 * One part of the game that a {@link Playtest} tests, e.g. "Level 2" or "Online races".
 * Its cost comes from its {@link FeatureType}. Once the playtest is open, the cost is the pot that
 * bug rewards for this feature are paid from.
 *
 * <p>The pot always adds up: tokenCost = tokensPaid + tokensRefunded + tokensLeft.
 */
@Entity
public class TestFeature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "playtest_id", nullable = false)
    private Playtest playtest;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FeatureType type;

    /** Copied from the type when the feature is created, so a later price change does not touch old playtests. */
    @Column(nullable = false)
    private long tokenCost;

    @Column(nullable = false)
    private long tokensPaid;

    @Column(nullable = false)
    private long tokensRefunded;

    /** For JPA only. */
    protected TestFeature() {
    }

    public TestFeature(Playtest playtest, String name, FeatureType type) {
        this.playtest = Objects.requireNonNull(playtest, "playtest");
        this.name = Objects.requireNonNull(name, "name");
        this.type = Objects.requireNonNull(type, "type");
        this.tokenCost = type.getTokenCost();
    }

    public long getTokensLeft() {
        return tokenCost - tokensPaid - tokensRefunded;
    }

    /** Pays a reward out of this feature's pot. The service checks the amount first; this is the safety net. */
    public void payOut(long tokens) {
        if (tokens <= 0 || tokens > getTokensLeft()) {
            throw new IllegalStateException("Reward must be between 1 and the tokens left");
        }
        tokensPaid += tokens;
    }

    /** Empties the pot when the playtest closes and returns how many tokens go back to the developer. */
    public long refundRemaining() {
        long left = getTokensLeft();
        tokensRefunded += left;
        return left;
    }

    public Long getId() {
        return id;
    }

    public Playtest getPlaytest() {
        return playtest;
    }

    public String getName() {
        return name;
    }

    public FeatureType getType() {
        return type;
    }

    public long getTokenCost() {
        return tokenCost;
    }

    public long getTokensPaid() {
        return tokensPaid;
    }

    public long getTokensRefunded() {
        return tokensRefunded;
    }
}
