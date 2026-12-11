package com.playtestmanager.controller;

import com.playtestmanager.dto.AuditEntryResponse;
import com.playtestmanager.dto.RecordLockResponse;
import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.service.AuditService;
import com.playtestmanager.service.RecordLockService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The record lock on reports and the audit log. */
@RestController
@RequestMapping("/api")
public class AuditController {

    private final RecordLockService lockService;
    private final AuditService auditService;

    public AuditController(RecordLockService lockService, AuditService auditService) {
        this.lockService = lockService;
        this.auditService = auditService;
    }

    /** A QA lead locks a report for 15 minutes while triaging it. */
    @PostMapping("/reports/{reportId}/lock")
    public RecordLockResponse lock(@RequestHeader(ApiHeaders.USER_ID) Long userId, @PathVariable Long reportId) {
        return lockService.lock(userId, reportId);
    }

    @DeleteMapping("/reports/{reportId}/lock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlock(@RequestHeader(ApiHeaders.USER_ID) Long userId, @PathVariable Long reportId) {
        lockService.unlock(userId, reportId);
    }

    @GetMapping("/reports/{reportId}/lock")
    public RecordLockResponse getLock(@PathVariable Long reportId) {
        return lockService.getLock(reportId);
    }

    /**
     * The audit log. With {@code recordType} and {@code recordId}: that record's history, oldest first.
     * Without: the 100 latest changes, newest first.
     */
    @GetMapping("/audit-log")
    public List<AuditEntryResponse> auditLog(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                             @RequestParam(required = false) AuditRecordType recordType,
                                             @RequestParam(required = false) Long recordId) {
        if (recordType != null && recordId != null) {
            return auditService.history(userId, recordType, recordId);
        }
        return auditService.latest(userId);
    }
}
