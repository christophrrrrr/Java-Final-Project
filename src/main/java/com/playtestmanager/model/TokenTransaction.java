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
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * One line in the token ledger: how many tokens moved from whom to whom, and why. Never changed after it is saved.
 *
 * <p>{@code fromUser} is empty when the tokens come from outside (a purchase) or from a playtest's pot.
 * {@code toUser} is empty when they leave the system (a cash-out) or go into a playtest's pot.
 * Use the static factory methods: each one fills in exactly the fields its type needs.
 */
@Entity
public class TokenTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    @Column(nullable = false)
    private long tokens;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_user_id")
    private User fromUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_user_id")
    private User toUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "playtest_id")
    private Playtest playtest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feature_id")
    private TestFeature feature;

    /** Simulated euros, only for purchases and cash-outs. */
    @Column(precision = 10, scale = 2)
    private BigDecimal euroAmount;

    @Column(length = 200)
    private String note;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** For JPA only. */
    protected TokenTransaction() {
    }

    private TokenTransaction(TransactionType type, long tokens, LocalDateTime createdAt) {
        if (tokens <= 0) {
            throw new IllegalArgumentException("Token amount must be greater than 0");
        }
        this.type = type;
        this.tokens = tokens;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public static TokenTransaction purchase(User developer, long tokens, BigDecimal euros, LocalDateTime now) {
        TokenTransaction t = new TokenTransaction(TransactionType.PURCHASE, tokens, now);
        t.toUser = developer;
        t.euroAmount = euros;
        return t;
    }

    public static TokenTransaction fundPlaytest(User developer, Playtest playtest, long tokens, LocalDateTime now) {
        TokenTransaction t = new TokenTransaction(TransactionType.FUND_PLAYTEST, tokens, now);
        t.fromUser = developer;
        t.playtest = playtest;
        return t;
    }

    public static TokenTransaction reward(TestFeature feature, User tester, long tokens, String note,
                                          LocalDateTime now) {
        TokenTransaction t = new TokenTransaction(TransactionType.REWARD, tokens, now);
        t.toUser = tester;
        t.playtest = feature.getPlaytest();
        t.feature = feature;
        t.note = note;
        return t;
    }

    public static TokenTransaction refund(User developer, Playtest playtest, long tokens, LocalDateTime now) {
        TokenTransaction t = new TokenTransaction(TransactionType.REFUND, tokens, now);
        t.toUser = developer;
        t.playtest = playtest;
        return t;
    }

    public static TokenTransaction cashOut(User tester, long tokens, BigDecimal euros, LocalDateTime now) {
        TokenTransaction t = new TokenTransaction(TransactionType.CASH_OUT, tokens, now);
        t.fromUser = tester;
        t.euroAmount = euros;
        return t;
    }

    public Long getId() {
        return id;
    }

    public TransactionType getType() {
        return type;
    }

    public long getTokens() {
        return tokens;
    }

    public User getFromUser() {
        return fromUser;
    }

    public User getToUser() {
        return toUser;
    }

    public Playtest getPlaytest() {
        return playtest;
    }

    public TestFeature getFeature() {
        return feature;
    }

    public BigDecimal getEuroAmount() {
        return euroAmount;
    }

    public String getNote() {
        return note;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
