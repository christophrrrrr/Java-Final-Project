package com.playtestmanager;

import com.playtestmanager.dto.BugReportRequest;
import com.playtestmanager.dto.KnownIssueResponse;
import com.playtestmanager.dto.ReportResponse;
import com.playtestmanager.exception.InvalidDuplicateException;
import com.playtestmanager.exception.ReportNotEligibleException;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.model.Severity;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.PlaytestRepository;
import com.playtestmanager.repository.TestFeatureRepository;
import com.playtestmanager.repository.UserRepository;
import com.playtestmanager.service.PayoutService;
import com.playtestmanager.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Runs the report queries and the triage-to-payout hand-over against H2 with the sample data.
 * Each test is rolled back afterwards.
 */
@SpringBootTest
@Transactional
class ReportTriageIntegrationTest {

    @Autowired
    ReportService reportService;
    @Autowired
    PayoutService payoutService;
    @Autowired
    UserRepository userRepository;
    @Autowired
    PlaytestRepository playtestRepository;
    @Autowired
    TestFeatureRepository featureRepository;

    private User user(String username) {
        return userRepository.findByUsername(username).orElseThrow();
    }

    private Playtest beta() {
        return playtestRepository.findAll().stream().filter(p -> p.getTitle().equals("Closed beta round 1"))
                .findFirst().orElseThrow();
    }

    @Test
    void knownIssues_listTheVerifiedBugsOfTheBetaBuild() {
        assertThat(reportService.listKnownIssues(beta().getBuild().getId()))
                .extracting(KnownIssueResponse::severity)
                .containsExactly(Severity.CRITICAL, Severity.MAJOR, Severity.MINOR);
    }

    @Test
    void submittedBugIsTriagedVerifiedAndThenPaid() {
        // Arrange
        Long qa = user("quinn.qa").getId();
        Long featureId = featureRepository.findByPlaytestIdOrderByIdAsc(beta().getId()).get(0).getId();
        ReportResponse bug = reportService.submitBugReport(user("leo.tester").getId(), beta().getId(),
                new BugReportRequest(featureId, "Boost does nothing after a crash", Severity.MAJOR,
                        "Crash, then press boost", "The car speeds up", "Nothing happens"));

        // Act
        reportService.changeStatus(qa, bug.id(), ReportStatus.IN_TRIAGE);
        reportService.changeStatus(qa, bug.id(), ReportStatus.VERIFIED);

        // Assert: finance can now create the payout, at the major bounty
        assertThat(payoutService.createPayout(user("fiona.finance").getId(), bug.id()).tokens()).isEqualTo(80);
    }

    @Test
    void duplicateInTheSampleDataPointsAtTheEarlierReportAndIsNotPaid() {
        ReportResponse duplicate = reportService.listReports(user("quinn.qa").getId(), beta().getId()).stream()
                .filter(r -> r.status() == ReportStatus.DUPLICATE).findFirst().orElseThrow();

        assertThat(duplicate.duplicateOfId()).isLessThan(duplicate.id());
        assertThrows(ReportNotEligibleException.class,
                () -> payoutService.createPayout(user("fiona.finance").getId(), duplicate.id()));
    }

    @Test
    void newerReportCannotBecomeTheOriginal() {
        Long qa = user("quinn.qa").getId();
        Long featureId = featureRepository.findByPlaytestIdOrderByIdAsc(beta().getId()).get(0).getId();
        Long older = reportService.listReports(qa, beta().getId()).stream()
                .filter(r -> r.status() == ReportStatus.NEW).findFirst().orElseThrow().id();
        Long newer = reportService.submitBugReport(user("tina.tester").getId(), beta().getId(),
                new BugReportRequest(featureId, "Colours again", Severity.MINOR, "Look", "Different", "Same")).id();
        reportService.changeStatus(qa, older, ReportStatus.IN_TRIAGE);

        assertThrows(InvalidDuplicateException.class, () -> reportService.markDuplicate(qa, older, newer));
    }
}
