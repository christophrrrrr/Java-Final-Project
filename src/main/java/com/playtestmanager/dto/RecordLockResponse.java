package com.playtestmanager.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.playtestmanager.model.RecordLock;

import java.time.LocalDateTime;

/** Whether a report is locked right now, and if so by whom and until when. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RecordLockResponse(
        Long reportId,
        boolean locked,
        Long holderId,
        String holderName,
        LocalDateTime lockedAt,
        LocalDateTime expiresAt) {

    public static RecordLockResponse from(RecordLock lock) {
        return new RecordLockResponse(lock.getReport().getId(), true, lock.getHolder().getId(),
                lock.getHolder().getDisplayName(), lock.getLockedAt(), lock.getExpiresAt());
    }

    public static RecordLockResponse unlocked(Long reportId) {
        return new RecordLockResponse(reportId, false, null, null, null, null);
    }
}
