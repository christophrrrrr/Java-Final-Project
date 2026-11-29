package com.playtestmanager.dto;

import com.playtestmanager.model.Platform;
import com.playtestmanager.model.PlaytestSession;
import com.playtestmanager.model.SessionStatus;

import java.time.LocalDateTime;

/** A session with how many places are still free. */
public record SessionResponse(
        Long id,
        Long playtestId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        int durationMinutes,
        int capacity,
        long placesTaken,
        long placesLeft,
        Platform platform,
        SessionStatus status) {

    public static SessionResponse from(PlaytestSession session, long placesTaken) {
        return new SessionResponse(session.getId(), session.getPlaytest().getId(), session.getStartTime(),
                session.endTime(), session.getDurationMinutes(), session.getCapacity(), placesTaken,
                Math.max(0, session.getCapacity() - placesTaken), session.getPlatform(), session.getStatus());
    }
}
