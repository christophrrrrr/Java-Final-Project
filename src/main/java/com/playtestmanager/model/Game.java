package com.playtestmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * A game in development, owned by one developer. Only a record (title, genre, owner):
 * the game itself lives outside the system. Has many {@link Build}s.
 */
@Entity
public class Game {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(length = 50)
    private String genre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** For JPA only. */
    protected Game() {
    }

    public Game(String title, String description, String genre, User owner, LocalDateTime createdAt) {
        this.title = Objects.requireNonNull(title, "title");
        this.description = description;
        this.genre = genre;
        this.owner = Objects.requireNonNull(owner, "owner");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    /** Changes the editable details. The owner and creation time never change. */
    public void updateDetails(String title, String description, String genre) {
        this.title = Objects.requireNonNull(title, "title");
        this.description = description;
        this.genre = genre;
    }

    public boolean isOwnedBy(User user) {
        return owner.getId() != null && owner.getId().equals(user.getId());
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getGenre() {
        return genre;
    }

    public User getOwner() {
        return owner;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
