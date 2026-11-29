package com.playtestmanager.dto;

import com.playtestmanager.model.FeatureType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body for adding a feature to a draft playtest. The cost comes from the type, so the client cannot pick it. */
public record FeatureRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name can be at most 100 characters")
        String name,

        @NotNull(message = "Type is required")
        FeatureType type) {
}
