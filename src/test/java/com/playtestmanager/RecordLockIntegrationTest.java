package com.playtestmanager;

import com.playtestmanager.dto.AuditEntryResponse;
import com.playtestmanager.exception.RecordLockedException;
import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.model.Severity;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BugReportRepository;
import com.playtestmanager.repository.UserRepository;
import com.playtestmanager.service.AuditService;
import com.playtestmanager.service.RecordLockService;
import com.playtestmanager.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The record lock and the audit log against H2 with the sample data: Quinn (QA lead) triages the NEW colours
 * report, Nadia (second QA lead) is locked out until Quinn releases it. Each test is rolled back afterwards.
 */
@SpringBootTest
@Transactional
class RecordLockIntegrationTest {

    @Autowired
    ReportService reportService;
    @Autowired
    RecordLockService lockService;
    @Autowired
    AuditService auditService;
    @Autowired
    UserRepository userRepository;
    @Autowired
    BugReportRepository bugReportRepository;

    private User user(String username) {
        return userRepository.findByUsername(username).orElseThrow();
    }

    private Long newColoursReport() {
        return bugReportRepository.findAll().stream()
                .filter(bug -> bug.getStatus() == ReportStatus.NEW)
                .map(BugReport::getId)
                .findFirst().orElseThrow();
    }

    @Test
    void sampleData_startsWithEveryReportUnlocked() {
        assertThat(lockService.getLock(newColoursReport()).locked()).isFalse();
    }

    @Test
    void secondQaLeadIsLockedOutButCanStillRead() {
        Long reportId = newColoursReport();
        Long quinn = user("quinn.qa").getId();
        Long nadia = user("nadia.qa").getId();

        reportService.changeStatus(quinn, reportId, ReportStatus.IN_TRIAGE);

        assertThrows(RecordLockedException.class,
                () -> reportService.changeSeverity(nadia, reportId, Severity.MAJOR));
        assertThat(reportService.getReport(nadia, reportId).status()).isEqualTo(ReportStatus.IN_TRIAGE);
        assertThat(lockService.getLock(reportId).holderId()).isEqualTo(quinn);

        lockService.unlock(quinn, reportId);
        reportService.changeSeverity(nadia, reportId, Severity.MAJOR);

        assertThat(lockService.getLock(reportId).holderId()).isEqualTo(nadia);
    }

    @Test
    void triageIsWrittenToTheAuditLog() {
        Long reportId = newColoursReport();
        User quinn = user("quinn.qa");

        reportService.changeStatus(quinn.getId(), reportId, ReportStatus.IN_TRIAGE);
        reportService.changeSeverity(quinn.getId(), reportId, Severity.MAJOR);

        List<AuditEntryResponse> history = auditService.history(quinn.getId(), AuditRecordType.REPORT, reportId);
        assertThat(history).extracting(AuditEntryResponse::field).containsExactly("status", "severity");
        assertThat(history.get(1).oldValue()).isEqualTo("MINOR");
        assertThat(history.get(1).newValue()).isEqualTo("MAJOR");
        assertThat(history).allSatisfy(entry -> assertThat(entry.changedByName()).isEqualTo("Quinn Larsen"));
    }

    @Test
    void sampleData_payoutsAndTriageAreAlreadyInTheLog() {
        Long fiona = user("fiona.finance").getId();

        assertThat(auditService.latest(fiona))
                .extracting(AuditEntryResponse::recordType)
                .contains(AuditRecordType.REPORT, AuditRecordType.PLAYTEST, AuditRecordType.PAYOUT);
    }
}
