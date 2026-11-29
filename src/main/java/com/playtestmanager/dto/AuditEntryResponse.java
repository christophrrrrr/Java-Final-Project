package com.playtestmanager.dto;

import com.playtestmanager.model.AuditEntry;
import com.playtestmanager.model.AuditRecordType;

import java.time.LocalDateTime;

/** One line of the audit log: who changed what on which record, when, old -> new. */
public record AuditEntryResponse(
        Long id,
        AuditRecordType recordType,
        Long recordId,
        String field,
        String oldValue,
        String newValue,
        Long changedById,
        String changedByName,
        LocalDateTime changedAt) {

    public static AuditEntryResponse from(AuditEntry entry) {
        return new AuditEntryResponse(entry.getId(), entry.getRecordType(), entry.getRecordId(), entry.getField(),
                entry.getOldValue(), entry.getNewValue(), entry.getChangedBy().getId(),
                entry.getChangedBy().getDisplayName(), entry.getChangedAt());
    }
}
