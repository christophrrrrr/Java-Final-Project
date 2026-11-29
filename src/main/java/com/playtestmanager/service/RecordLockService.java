package com.playtestmanager.service;

import com.playtestmanager.dto.RecordLockResponse;
import com.playtestmanager.exception.RecordLockedException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.RecordLock;
import com.playtestmanager.model.Report;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.RecordLockRepository;
import com.playtestmanager.repository.ReportRepository;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * The record lock on reports: one QA lead triages a report at a time.
 *
 * <p>Rules:
 * <ul>
 *   <li>only a QA lead locks a report; every triage action in {@link ReportService} takes or renews the lock</li>
 *   <li>while another user holds an active lock, any change throws {@link RecordLockedException} (409)</li>
 *   <li>a lock lasts {@link RecordLock#DURATION} (15 minutes) after the holder's last action, then anyone can
 *       take it over</li>
 *   <li>reading a report never needs the lock, so other users can look at it meanwhile</li>
 *   <li>the holder releases the lock; an admin can release any lock</li>
 * </ul>
 *
 * <p>Two users can't both get the lock: everything runs in one {@code @Transactional} method, the existing lock
 * row is read with SELECT ... FOR UPDATE, and the unique {@code report_id} column stops a second new row.
 */
@Service
@Transactional
public class RecordLockService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final RecordLockRepository lockRepository;
    private final ReportRepository reportRepository;
    private final UserService userService;
    private final Clock clock;

    public RecordLockService(RecordLockRepository lockRepository, ReportRepository reportRepository,
                             UserService userService, Clock clock) {
        this.lockRepository = lockRepository;
        this.reportRepository = reportRepository;
        this.userService = userService;
        this.clock = clock;
    }

    /** A QA lead starts triaging a report: takes the lock, or renews it if they already hold it. */
    public RecordLockResponse lock(Long userId, Long reportId) {
        User user = userService.requireUser(userId);
        if (!user.hasRole(Role.QA_LEAD)) {
            throw new UnauthorizedActionException("Only a QA lead can lock a report for triage");
        }
        return RecordLockResponse.from(claim(user, requireReport(reportId)));
    }

    /** The holder (or an admin) releases the lock. Releasing a report that is not locked does nothing. */
    public void unlock(Long userId, Long reportId) {
        User user = userService.requireUser(userId);
        requireReport(reportId);
        Optional<RecordLock> lock = lockRepository.findForUpdateByReportId(reportId);
        if (lock.isEmpty() || !lock.get().isActiveAt(now())) {
            lock.ifPresent(lockRepository::delete);
            return;
        }
        if (!lock.get().isHeldBy(user) && !user.hasRole(Role.ADMIN)) {
            throw lockedBy(lock.get());
        }
        lockRepository.delete(lock.get());
    }

    /** Anyone may ask whether a report is locked. */
    @Transactional(readOnly = true)
    public RecordLockResponse getLock(Long reportId) {
        requireReport(reportId);
        LocalDateTime now = now();
        return lockRepository.findByReportId(reportId)
                .filter(lock -> lock.isActiveAt(now))
                .map(RecordLockResponse::from)
                .orElseGet(() -> RecordLockResponse.unlocked(reportId));
    }

    /**
     * For {@link ReportService}: gives {@code user} the lock on {@code report} for another 15 minutes.
     *
     * @throws RecordLockedException if someone else holds an active lock
     */
    public RecordLock claim(User user, Report report) {
        LocalDateTime now = now();
        Optional<RecordLock> existing = lockRepository.findForUpdateByReportId(report.getId());
        if (existing.isPresent()) {
            RecordLock lock = existing.get();
            if (lock.isActiveAt(now) && !lock.isHeldBy(user)) {
                throw lockedBy(lock);
            }
            lock.hand(user, now);
            return lock;
        }
        try {
            return lockRepository.saveAndFlush(new RecordLock(report, user, now));
        } catch (DataIntegrityViolationException | ConcurrencyFailureException ex) {
            // another request inserted the lock row between our read and our insert
            throw new RecordLockedException("Report " + report.getId()
                    + " was just locked by another user, try again in a moment");
        }
    }

    /**
     * For {@link ReportService}: refuses a change while someone else holds an active lock, without taking the lock.
     * Used for the developer marking a bug FIXED, which is not triage.
     */
    @Transactional(readOnly = true)
    public void requireNotLockedByOther(User user, Report report) {
        LocalDateTime now = now();
        lockRepository.findByReportId(report.getId())
                .filter(lock -> lock.isActiveAt(now) && !lock.isHeldBy(user))
                .ifPresent(lock -> {
                    throw lockedBy(lock);
                });
    }

    /** For {@link ReportService}: drops the lock once a report reaches a final status. */
    public void release(Report report) {
        lockRepository.findForUpdateByReportId(report.getId()).ifPresent(lockRepository::delete);
    }

    private RecordLockedException lockedBy(RecordLock lock) {
        return new RecordLockedException("Report " + lock.getReport().getId() + " is being triaged by "
                + lock.getHolder().getDisplayName() + " until " + lock.getExpiresAt().format(TIME));
    }

    private Report requireReport(Long reportId) {
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report", reportId));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
