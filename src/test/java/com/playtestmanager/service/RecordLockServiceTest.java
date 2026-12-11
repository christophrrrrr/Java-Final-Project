package com.playtestmanager.service;

import com.playtestmanager.TestData;
import com.playtestmanager.dto.RecordLockResponse;
import com.playtestmanager.exception.RecordLockedException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.RecordLock;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.Severity;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.RecordLockRepository;
import com.playtestmanager.repository.ReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecordLockServiceTest {

    @Mock
    RecordLockRepository lockRepository;
    @Mock
    ReportRepository reportRepository;
    @Mock
    UserService userService;

    RecordLockService service;

    User quinn = TestData.user(5L, Role.QA_LEAD);
    User nadia = TestData.user(9L, Role.QA_LEAD);
    User tester = TestData.user(3L, Role.TESTER);
    User admin = TestData.user(7L, Role.ADMIN);
    BugReport bug = TestData.bugReport(50L,
            TestData.feature(40L, TestData.openPlaytest(30L, TestData.build(20L,
                    TestData.game(10L, TestData.user(1L, Role.DEVELOPER)))), FeatureType.LEVEL),
            tester, Severity.MAJOR, ReportStatus.NEW);

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TestData.NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new RecordLockService(lockRepository, reportRepository, userService, fixedClock);
    }

    private void callerIs(User user) {
        when(userService.requireUser(user.getId())).thenReturn(user);
    }

    private void reportExists() {
        when(reportRepository.findById(50L)).thenReturn(Optional.of(bug));
    }

    private RecordLock existingLock(User holder, int minutesAgo) {
        RecordLock lock = new RecordLock(bug, holder, TestData.NOW.minusMinutes(minutesAgo));
        when(lockRepository.findForUpdateByReportId(50L)).thenReturn(Optional.of(lock));
        return lock;
    }

    // --- taking the lock ---

    @Test
    void lock_qaLeadGetsAFreeReportForFifteenMinutes() {
        // Arrange
        callerIs(quinn);
        reportExists();
        when(lockRepository.findForUpdateByReportId(50L)).thenReturn(Optional.empty());
        when(lockRepository.saveAndFlush(any(RecordLock.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        RecordLockResponse response = service.lock(5L, 50L);

        // Assert
        assertThat(response.locked()).isTrue();
        assertThat(response.holderId()).isEqualTo(5L);
        assertThat(response.expiresAt()).isEqualTo(TestData.NOW.plusMinutes(15));
    }

    @Test
    void lock_secondQaLeadIsRefusedWhileTheLockHolds() {
        callerIs(nadia);
        reportExists();
        RecordLock lock = existingLock(quinn, 5);

        RecordLockedException ex = assertThrows(RecordLockedException.class, () -> service.lock(9L, 50L));

        assertThat(ex.getMessage()).contains("User 5").contains("10:10");
        assertThat(lock.isHeldBy(quinn)).isTrue();
    }

    @Test
    void lock_holderRenewsTheirOwnLock() {
        callerIs(quinn);
        reportExists();
        RecordLock lock = existingLock(quinn, 10);

        service.lock(5L, 50L);

        assertThat(lock.getExpiresAt()).isEqualTo(TestData.NOW.plusMinutes(15));
        verify(lockRepository, never()).saveAndFlush(any());
    }

    @Test
    void lock_expiredLockIsTakenOverByTheNextQaLead() {
        callerIs(nadia);
        reportExists();
        RecordLock lock = existingLock(quinn, 15);

        service.lock(9L, 50L);

        assertThat(lock.isHeldBy(nadia)).isTrue();
        assertThat(lock.getExpiresAt()).isEqualTo(TestData.NOW.plusMinutes(15));
    }

    @Test
    void lock_onlyQaLeads() {
        callerIs(tester);

        assertThrows(UnauthorizedActionException.class, () -> service.lock(3L, 50L));
        verify(lockRepository, never()).saveAndFlush(any());
    }

    @Test
    void lock_unknownReport() {
        callerIs(quinn);
        when(reportRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.lock(5L, 99L));
    }

    @Test
    void claim_lostRaceForANewLockIsAConflict() {
        // two requests both saw no lock; the database's unique report_id refuses the second insert
        when(lockRepository.findForUpdateByReportId(50L)).thenReturn(Optional.empty());
        when(lockRepository.saveAndFlush(any(RecordLock.class)))
                .thenThrow(new DataIntegrityViolationException("unique report_id"));

        assertThrows(RecordLockedException.class, () -> service.claim(nadia, bug));
    }

    // --- releasing ---

    @Test
    void unlock_holderReleasesTheLock() {
        callerIs(quinn);
        reportExists();
        RecordLock lock = existingLock(quinn, 2);

        service.unlock(5L, 50L);

        verify(lockRepository).delete(lock);
    }

    @Test
    void unlock_otherQaLeadCannotRelease() {
        callerIs(nadia);
        reportExists();
        RecordLock lock = existingLock(quinn, 2);

        assertThrows(RecordLockedException.class, () -> service.unlock(9L, 50L));
        verify(lockRepository, never()).delete(lock);
    }

    @Test
    void unlock_adminCanReleaseAnyLock() {
        callerIs(admin);
        reportExists();
        RecordLock lock = existingLock(quinn, 2);

        service.unlock(7L, 50L);

        verify(lockRepository).delete(lock);
    }

    // --- reading ---

    @Test
    void getLock_showsHolderWhileActive() {
        reportExists();
        when(lockRepository.findByReportId(50L)).thenReturn(Optional.of(
                new RecordLock(bug, quinn, TestData.NOW.minusMinutes(1))));

        RecordLockResponse response = service.getLock(50L);

        assertThat(response.locked()).isTrue();
        assertThat(response.holderName()).isEqualTo("User 5");
    }

    @Test
    void getLock_expiredLockShowsAsUnlocked() {
        reportExists();
        when(lockRepository.findByReportId(50L)).thenReturn(Optional.of(
                new RecordLock(bug, quinn, TestData.NOW.minusMinutes(16))));

        assertThat(service.getLock(50L).locked()).isFalse();
    }

    @Test
    void requireNotLockedByOther_refusesWhileSomeoneElseHoldsIt() {
        when(lockRepository.findByReportId(50L)).thenReturn(Optional.of(
                new RecordLock(bug, quinn, TestData.NOW.minusMinutes(1))));

        assertThrows(RecordLockedException.class, () -> service.requireNotLockedByOther(tester, bug));
        assertDoesNotThrow(() -> service.requireNotLockedByOther(quinn, bug));
    }
}
