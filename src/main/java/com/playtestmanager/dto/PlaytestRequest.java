package com.playtestmanager.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Body for creating a playtest. That the end date is not before the start date is checked in PlaytestService. */
public record PlaytestRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 100, message = "Title can be at most 100 characters")
        String title,

        @NotNull(message = "Budget is required")
        @Positive(message = "Budget must be greater than 0")
        @Digits(integer = 8, fraction = 2, message = "Budget can have at most 2 decimals")
        BigDecimal budget,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate) {
}
