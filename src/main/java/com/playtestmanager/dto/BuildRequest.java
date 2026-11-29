package com.playtestmanager.dto;

import com.playtestmanager.model.Platform;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

/** Body for adding a build (a version) to a game. */
public record BuildRequest(
        @NotBlank(message = "Version is required")
        @Size(max = 30, message = "Version can be at most 30 characters")
        String version,

        @NotNull(message = "Platform is required")
        Platform platform,

        @URL(message = "Download link must be a valid URL")
        @Size(max = 500, message = "Download link can be at most 500 characters")
        String downloadUrl) {
}
