package com.playtestmanager.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Body for paying a tester a reward out of a feature's pot. */
public record RewardRequest(
        @NotNull(message = "Tester id is required")
        Long testerId,

        @NotNull(message = "Tokens is required")
        @Positive(message = "Tokens must be greater than 0")
        @Max(value = 100_000, message = "At most 100000 tokens per transaction")
        Long tokens,

        @Size(max = 200, message = "Note can be at most 200 characters")
        String note) {
}
