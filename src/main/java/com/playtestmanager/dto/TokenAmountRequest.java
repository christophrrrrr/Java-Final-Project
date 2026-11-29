package com.playtestmanager.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body for buying tokens or cashing them out. */
public record TokenAmountRequest(
        @NotNull(message = "Tokens is required")
        @Positive(message = "Tokens must be greater than 0")
        @Max(value = 100_000, message = "At most 100000 tokens per transaction")
        Long tokens) {
}
