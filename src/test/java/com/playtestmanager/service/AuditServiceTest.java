package com.playtestmanager.service;

import com.playtestmanager.TestData;
import com.playtestmanager.dto.AuditEntryResponse;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.AuditEntry;
import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.Severity;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.AuditEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    AuditEntryRepository auditRepository;
    @Mock
    UserService userService;

    AuditService service;

    User quinn = TestData.user(5L, Role.QA_LEAD);
    User tester = TestData.user(3L, Role.TESTER);
    User finance = TestData.user(6L, Role.FINANCE);

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TestData.NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new AuditService(auditRepository, userService, fixedClock);
    }

    @Test
    void record_savesWhoWhenAndOldToNew() {
        // Act
        service.record(quinn, AuditRecordType.REPORT, 50L, "severity", Severity.MAJOR, Severity.CRITICAL);

        // Assert
        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(auditRepository).save(captor.capture());
        AuditEntry entry = captor.getValue();
        assertThat(entry.getRecordType()).isEqualTo(AuditRecordType.REPORT);
        assertThat(entry.getRecordId()).isEqualTo(50L);
        assertThat(entry.getField()).isEqualTo("severity");
        assertThat(entry.getOldValue()).isEqualTo("MAJOR");
        assertThat(entry.getNewValue()).isEqualTo("CRITICAL");
        assertThat(entry.getChangedBy()).isSameAs(quinn);
        assertThat(entry.getChangedAt()).isEqualTo(TestData.NOW);
    }

    @Test
    void record_skipsAChangeToTheSameValue() {
        service.record(quinn, AuditRecordType.REPORT, 50L, "severity", Severity.MAJOR, Severity.MAJOR);

        verify(auditRepository, never()).save(any());
    }

    @Test
    void history_qaLeadReadsARecordOldestFirst() {
        when(userService.requireUser(5L)).thenReturn(quinn);
        when(auditRepository.findByRecordTypeAndRecordIdOrderByChangedAtAscIdAsc(AuditRecordType.PLAYTEST, 30L))
                .thenReturn(List.of(new AuditEntry(AuditRecordType.PLAYTEST, 30L, "budget", "0", "800", finance,
                        TestData.NOW)));

        List<AuditEntryResponse> history = service.history(5L, AuditRecordType.PLAYTEST, 30L);

        assertThat(history).singleElement().satisfies(entry -> {
            assertThat(entry.oldValue()).isEqualTo("0");
            assertThat(entry.newValue()).isEqualTo("800");
            assertThat(entry.changedById()).isEqualTo(6L);
        });
    }

    @Test
    void history_testerCannotReadTheLog() {
        when(userService.requireUser(3L)).thenReturn(tester);

        assertThrows(UnauthorizedActionException.class, () -> service.history(3L, AuditRecordType.REPORT, 50L));
    }

    @Test
    void latest_financeReadsTheLatestChanges() {
        when(userService.requireUser(6L)).thenReturn(finance);
        when(auditRepository.findTop100ByOrderByChangedAtDescIdDesc()).thenReturn(List.of());

        assertThat(service.latest(6L)).isEmpty();
    }
}
