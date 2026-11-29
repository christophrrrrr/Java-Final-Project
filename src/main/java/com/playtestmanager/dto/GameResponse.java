package com.playtestmanager.dto;

import com.playtestmanager.model.Game;

import java.time.LocalDateTime;

public record GameResponse(
        Long id,
        String title,
        String description,
        String genre,
        Long ownerId,
        String ownerName,
        LocalDateTime createdAt) {

    public static GameResponse from(Game game) {
        return new GameResponse(game.getId(), game.getTitle(), game.getDescription(), game.getGenre(),
                game.getOwner().getId(), game.getOwner().getDisplayName(), game.getCreatedAt());
    }
}
