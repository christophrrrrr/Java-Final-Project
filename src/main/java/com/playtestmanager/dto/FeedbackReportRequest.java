package com.playtestmanager.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body for submitting feedback: fun and difficulty from 1 to 5, comments optional. */
public record FeedbackReportRequest(
        @NotNull(message = "Fun rating is required")
        @Min(value = 1, message = "Fun rating must be between 1 and 5")
        @Max(value = 5, message = "Fun rating must be between 1 and 5")
        Integer funRating,

        @NotNull(message = "Difficulty rating is required")
        @Min(value = 1, message = "Difficulty rating must be between 1 and 5")
        @Max(value = 5, message = "Difficulty rating must be between 1 and 5")
        Integer difficultyRating,

        @Size(max = 2000, message = "Comments can be at most 2000 characters")
        String comments) {
}
