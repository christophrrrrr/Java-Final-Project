package com.playtestmanager.dto;

import com.playtestmanager.model.Platform;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Body for creating a playtest session. That the start lies in the future and within the playtest's dates is
 * checked in SessionService.
 */
public record SessionRequest(
        @NotNull(message = "Start time is required")
        LocalDateTime startTime,

        @Min(value = 15, message = "A session lasts at least 15 minutes")
        @Max(value = 480, message = "A session lasts at most 8 hours")
        int durationMinutes,

        @Min(value = 1, message = "Capacity must be at least 1")
        @Max(value = 100, message = "Capacity can be at most 100")
        int capacity,

        @NotNull(message = "Platform is required")
        Platform platform) {
}
