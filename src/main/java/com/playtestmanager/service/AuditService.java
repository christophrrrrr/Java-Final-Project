package com.playtestmanager.service;

import com.playtestmanager.dto.AuditEntryResponse;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.AuditEntry;
import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.AuditEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The audit log: who changed a severity, status, budget, reward rule or payout, when, and old -> new.
 *
 * <p>The other services call {@link #record} inside their own transaction, so if the change is rolled back the
 * entry is rolled back with it, and a change can never be saved without its entry. Only QA leads, finance and
 * admins can read the log.
 */
@Service
@Transactional
public class AuditService {

    private static final Set<Role> MAY_READ = EnumSet.of(Role.QA_LEAD, Role.FINANCE, Role.ADMIN);

    private final AuditEntryRepository auditRepository;
    private final UserService userService;
    private final Clock clock;

    public AuditService(AuditEntryRepository auditRepository, UserService userService, Clock clock) {
        this.auditRepository = auditRepository;
        this.userService = userService;
        this.clock = clock;
    }

    /** Adds one entry. Nothing is written when the value did not actually change. */
    public void record(User changedBy, AuditRecordType recordType, Long recordId, String field,
                       Object oldValue, Object newValue) {
        String before = oldValue == null ? null : oldValue.toString();
        String after = newValue == null ? null : newValue.toString();
        if (Objects.equals(before, after)) {
            return;
        }
        auditRepository.save(new AuditEntry(recordType, recordId, field, before, after, changedBy,
                LocalDateTime.now(clock)));
    }

    /** The history of one record, oldest first. */
    @Transactional(readOnly = true)
    public List<AuditEntryResponse> history(Long userId, AuditRecordType recordType, Long recordId) {
        requireReader(userId);
        return auditRepository.findByRecordTypeAndRecordIdOrderByChangedAtAscIdAsc(recordType, recordId).stream()
                .map(AuditEntryResponse::from)
                .toList();
    }

    /** The 100 latest changes on any record, newest first. */
    @Transactional(readOnly = true)
    public List<AuditEntryResponse> latest(Long userId) {
        requireReader(userId);
        return auditRepository.findTop100ByOrderByChangedAtDescIdDesc().stream()
                .map(AuditEntryResponse::from)
                .toList();
    }

    private void requireReader(Long userId) {
        User user = userService.requireUser(userId);
        if (!MAY_READ.contains(user.getRole())) {
            throw new UnauthorizedActionException("Only QA leads, finance and admins can read the audit log");
        }
    }
}
