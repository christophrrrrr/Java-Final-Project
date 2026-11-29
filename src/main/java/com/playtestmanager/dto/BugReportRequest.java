package com.playtestmanager.dto;

import com.playtestmanager.model.Severity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body for submitting a bug. That the feature belongs to the playtest is checked in ReportService. */
public record BugReportRequest(
        @NotNull(message = "Feature is required")
        Long featureId,

        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title can be at most 150 characters")
        String title,

        @NotNull(message = "Severity is required")
        Severity severity,

        @NotBlank(message = "Steps to reproduce are required")
        @Size(max = 2000, message = "Steps to reproduce can be at most 2000 characters")
        String stepsToReproduce,

        @NotBlank(message = "Expected result is required")
        @Size(max = 500, message = "Expected result can be at most 500 characters")
        String expectedResult,

        @NotBlank(message = "Actual result is required")
        @Size(max = 500, message = "Actual result can be at most 500 characters")
        String actualResult) {
}
