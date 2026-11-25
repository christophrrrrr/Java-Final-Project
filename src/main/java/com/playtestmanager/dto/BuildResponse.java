package com.playtestmanager.dto;

import com.playtestmanager.model.Build;
import com.playtestmanager.model.Platform;

import java.time.LocalDateTime;

public record BuildResponse(
        Long id,
        Long gameId,
        String version,
        Platform platform,
        String downloadUrl,
        LocalDateTime createdAt) {

    public static BuildResponse from(Build build) {
        return new BuildResponse(build.getId(), build.getGame().getId(), build.getVersion(), build.getPlatform(),
                build.getDownloadUrl(), build.getCreatedAt());
    }
}
