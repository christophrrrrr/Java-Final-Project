package com.playtestmanager.dto;

import com.playtestmanager.model.ReportStatus;
import jakarta.validation.constraints.NotNull;

/** Body for moving a report one step in the triage workflow. */
public record StatusChangeRequest(
        @NotNull(message = "Status is required")
        ReportStatus status) {
}
