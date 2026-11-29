package com.playtestmanager.dto;

import com.playtestmanager.model.Severity;
import jakarta.validation.constraints.NotNull;

/** Body for correcting a bug's severity during triage. */
public record SeverityRequest(
        @NotNull(message = "Severity is required")
        Severity severity) {
}
