package com.playtestmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Objects;

/**
 * A login account. Every user has one {@link Role}.
 *
 * <p>Area A added the minimal version so games can be linked to their owner, area B added the {@link Platform} a
 * tester plays on, area E added the email. What each role may do is checked in the services, which throw
 * {@code UnauthorizedActionException} (403).
 */
@Entity
@Table(name = "app_user") // "user" is a reserved word in H2
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, length = 100)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(unique = true, length = 120)
    private String email;

    /** The platform a tester plays on. Empty for users who don't test. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Platform platform;

    /** For JPA only. */
    protected User() {
    }

    public User(String username, String displayName, Role role) {
        this.username = Objects.requireNonNull(username, "username");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.role = Objects.requireNonNull(role, "role");
    }

    /** A user with the platform they play on, e.g. a tester. */
    public User(String username, String displayName, Role role, Platform platform) {
        this(username, displayName, role);
        this.platform = platform;
    }

    /** Sets or changes the contact email. Blank means no email. */
    public void changeEmail(String newEmail) {
        this.email = newEmail == null || newEmail.isBlank() ? null : newEmail.strip();
    }

    public boolean hasRole(Role expected) {
        return role == expected;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Role getRole() {
        return role;
    }

    public String getEmail() {
        return email;
    }

    public Platform getPlatform() {
        return platform;
    }
}
