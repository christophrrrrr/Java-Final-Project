package com.playtestmanager.dto;

import jakarta.validation.constraints.NotNull;

/** Body for marking a bug as a duplicate: the id of the report it duplicates. */
public record DuplicateRequest(
        @NotNull(message = "Original report is required")
        Long originalId) {
}
