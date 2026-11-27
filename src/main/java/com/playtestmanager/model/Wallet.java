package com.playtestmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Version;

import java.util.Objects;

/**
 * The token balance of one user. Tokens are whole numbers, so sums always add up exactly.
 * The balance only changes together with a {@link TokenTransaction}, see TokenLedgerService.
 *
 * <p>{@code @Version} is optimistic locking: if two requests change the same wallet at the same time,
 * the second save fails instead of silently overwriting the first.
 */
@Entity
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false)
    private long balance;

    @Version
    private Long version;

    /** For JPA only. */
    protected Wallet() {
    }

    /** A new wallet is empty. */
    public Wallet(User user) {
        this.user = Objects.requireNonNull(user, "user");
    }

    public boolean canAfford(long tokens) {
        return balance >= tokens;
    }

    public void credit(long tokens) {
        requirePositive(tokens);
        balance += tokens;
    }

    /** The service checks {@link #canAfford} first and throws a proper error; this is the last safety net. */
    public void debit(long tokens) {
        requirePositive(tokens);
        if (!canAfford(tokens)) {
            throw new IllegalStateException("Wallet balance cannot go below 0");
        }
        balance -= tokens;
    }

    private static void requirePositive(long tokens) {
        if (tokens <= 0) {
            throw new IllegalArgumentException("Token amount must be greater than 0");
        }
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public long getBalance() {
        return balance;
    }
}
