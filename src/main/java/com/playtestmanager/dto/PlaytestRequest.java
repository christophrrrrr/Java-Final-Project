package com.playtestmanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Body for creating a playtest. That the end date is not before the start date is checked in PlaytestService.
 * The cost is not part of the request: it comes from the features added afterwards.
 */
public record PlaytestRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 100, message = "Title can be at most 100 characters")
        String title,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate) {
}
