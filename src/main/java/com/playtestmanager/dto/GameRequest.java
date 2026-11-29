package com.playtestmanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for creating or updating a game. */
public record GameRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 100, message = "Title can be at most 100 characters")
        String title,

        @Size(max = 2000, message = "Description can be at most 2000 characters")
        String description,

        @Size(max = 50, message = "Genre can be at most 50 characters")
        String genre) {
}
