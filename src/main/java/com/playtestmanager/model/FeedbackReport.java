package com.playtestmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * General feedback on a playtest: how fun and how difficult it was (1-5 each), plus comments.
 * Goes through the same triage workflow as a bug, but never earns a reward.
 *
 * <p>Columns are nullable in the database because bug reports share the table.
 */
@Entity
@DiscriminatorValue("FEEDBACK")
public class FeedbackReport extends Report {

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    @Column
    private Integer funRating;

    @Column
    private Integer difficultyRating;

    @Column(length = 2000)
    private String comments;

    /** For JPA only. */
    protected FeedbackReport() {
    }

    public FeedbackReport(Playtest playtest, User author, int funRating, int difficultyRating, String comments,
                          LocalDateTime submittedAt) {
        super(playtest, author, submittedAt);
        this.funRating = requireRating(funRating, "funRating");
        this.difficultyRating = requireRating(difficultyRating, "difficultyRating");
        this.comments = Objects.requireNonNullElse(comments, "");
    }

    /** Safety net; the request is already validated with @Min/@Max. */
    private static int requireRating(int rating, String name) {
        if (rating < MIN_RATING || rating > MAX_RATING) {
            throw new IllegalArgumentException(name + " must be between " + MIN_RATING + " and " + MAX_RATING);
        }
        return rating;
    }

    @Override
    public String getType() {
        return "FEEDBACK";
    }

    public int getFunRating() {
        return funRating;
    }

    public int getDifficultyRating() {
        return difficultyRating;
    }

    public String getComments() {
        return comments;
    }
}
