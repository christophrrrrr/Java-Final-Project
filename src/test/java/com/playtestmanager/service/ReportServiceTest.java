package com.playtestmanager.service;

import static org.mockito.Mockito.verifyNoInteractions;
import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.exception.RecordLockedException;
import com.playtestmanager.TestData;
import com.playtestmanager.dto.BugReportRequest;
import com.playtestmanager.dto.FeedbackReportRequest;
import com.playtestmanager.dto.KnownIssueResponse;
import com.playtestmanager.dto.ReportResponse;
import com.playtestmanager.exception.InvalidDuplicateException;
import com.playtestmanager.exception.InvalidReportStateException;
import com.playtestmanager.exception.InvalidStatusTransitionException;
import com.playtestmanager.exception.PlaytestClosedException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.FeedbackReport;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.Report;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.Severity;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BugReportRepository;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.ReportRepository;
import com.playtestmanager.repository.TestFeatureRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    ReportRepository reportRepository;
    @Mock
    BugReportRepository bugReportRepository;
    @Mock
    TestFeatureRepository featureRepository;
    @Mock
    BuildRepository buildRepository;
    @Mock
    PlaytestService playtestService;
    @Mock
    UserService userService;
    @Mock
    RecordLockService lockService;
    @Mock
    AuditService auditService;

    ReportService service;

    User developer = TestData.user(1L, Role.DEVELOPER);
    User otherDeveloper = TestData.user(2L, Role.DEVELOPER);
    User tester = TestData.user(3L, Role.TESTER);
    User otherTester = TestData.user(4L, Role.TESTER);
    User qaLead = TestData.user(5L, Role.QA_LEAD);
    User finance = TestData.user(6L, Role.FINANCE);
    Build build = TestData.build(20L, TestData.game(10L, developer));
    Playtest playtest = TestData.openPlaytest(30L, build);
    TestFeature feature = TestData.feature(40L, playtest, FeatureType.LEVEL);

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TestData.NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new ReportService(reportRepository, bugReportRepository, featureRepository, buildRepository,
                playtestService, userService, lockService, auditService, fixedClock);
    }

    private BugReport bug(Long id, User author, ReportStatus status) {
        return TestData.bugReport(id, feature, author, Severity.MAJOR, status);
    }

    private BugReportRequest bugRequest(Long featureId) {
        return new BugReportRequest(featureId, "  Crash on level 2  ", Severity.CRITICAL, "Jump twice",
                "Lands on the ledge", "Game closes");
    }

    private void callerIs(User user) {
        when(userService.requireUser(user.getId())).thenReturn(user);
    }

    private void reportExists(Report report) {
        when(reportRepository.findById(report.getId())).thenReturn(Optional.of(report));
    }

    // --- submitting ---

    @Test
    void submitBugReport_savesNewBugWithItsDetails() {
        // Arrange
        callerIs(tester);
        when(playtestService.requireOpenPlaytest(30L)).thenReturn(playtest);
        when(featureRepository.findById(40L)).thenReturn(Optional.of(feature));
        when(reportRepository.save(any(Report.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        ReportResponse response = service.submitBugReport(3L, 30L, bugRequest(40L));

        // Assert
        assertThat(response.status()).isEqualTo(ReportStatus.NEW);
        assertThat(response.type()).isEqualTo("BUG");
        assertThat(response.title()).isEqualTo("Crash on level 2");
        assertThat(response.featureId()).isEqualTo(40L);
        assertThat(response.authorId()).isEqualTo(3L);
        assertThat(response.submittedAt()).isEqualTo(TestData.NOW);
        assertThat(response.nextStatuses()).containsExactly(ReportStatus.IN_TRIAGE);
    }

    @Test
    void submitBugReport_rejectsUserWhoIsNotATester() {
        callerIs(developer);

        assertThrows(UnauthorizedActionException.class, () -> service.submitBugReport(1L, 30L, bugRequest(40L)));
        verify(reportRepository, never()).save(any());
    }

    @Test
    void submitBugReport_rejectsClosedPlaytest() {
        callerIs(tester);
        when(playtestService.requireOpenPlaytest(30L)).thenThrow(new PlaytestClosedException(30L));

        assertThrows(PlaytestClosedException.class, () -> service.submitBugReport(3L, 30L, bugRequest(40L)));
        verify(reportRepository, never()).save(any());
    }

    @Test
    void submitBugReport_rejectsFeatureOfAnotherPlaytest() {
        Playtest otherPlaytest = TestData.openPlaytest(31L, build);
        TestFeature otherFeature = TestData.feature(41L, otherPlaytest, FeatureType.LEVEL);
        callerIs(tester);
        when(playtestService.requireOpenPlaytest(30L)).thenReturn(playtest);
        when(featureRepository.findById(41L)).thenReturn(Optional.of(otherFeature));

        assertThrows(ResourceNotFoundException.class, () -> service.submitBugReport(3L, 30L, bugRequest(41L)));
        verify(reportRepository, never()).save(any());
    }

    @Test
    void submitFeedbackReport_savesRatingsAndComments() {
        callerIs(tester);
        when(playtestService.requireOpenPlaytest(30L)).thenReturn(playtest);
        when(reportRepository.save(any(Report.class))).thenAnswer(call -> call.getArgument(0));

        ReportResponse response = service.submitFeedbackReport(3L, 30L, new FeedbackReportRequest(4, 2, null));

        assertThat(response.type()).isEqualTo("FEEDBACK");
        assertThat(response.funRating()).isEqualTo(4);
        assertThat(response.difficultyRating()).isEqualTo(2);
        assertThat(response.comments()).isEmpty();
        assertThat(response.title()).isNull();
    }

    @Test
    void submitFeedbackReport_rejectsUserWhoIsNotATester() {
        callerIs(qaLead);

        assertThrows(UnauthorizedActionException.class,
                () -> service.submitFeedbackReport(5L, 30L, new FeedbackReportRequest(4, 2, "")));
    }

    // --- status changes ---

    @Test
    void changeStatus_qaLeadMovesReportOneStep() {
        BugReport bug = bug(50L, tester, ReportStatus.NEW);
        callerIs(qaLead);
        reportExists(bug);

        ReportResponse response = service.changeStatus(5L, 50L, ReportStatus.IN_TRIAGE);

        assertThat(response.status()).isEqualTo(ReportStatus.IN_TRIAGE);
        assertThat(bug.getStatus()).isEqualTo(ReportStatus.IN_TRIAGE);
    }

    @Test
    void changeStatus_rejectsChangeTheWorkflowDoesNotAllow() {
        BugReport bug = bug(50L, tester, ReportStatus.NEW);
        callerIs(qaLead);
        reportExists(bug);

        assertThrows(InvalidStatusTransitionException.class, () -> service.changeStatus(5L, 50L, ReportStatus.CLOSED));
        assertThat(bug.getStatus()).isEqualTo(ReportStatus.NEW);
    }

    @Test
    void changeStatus_testerCannotTriage() {
        BugReport bug = bug(50L, tester, ReportStatus.NEW);
        callerIs(tester);
        reportExists(bug);

        assertThrows(UnauthorizedActionException.class,
                () -> service.changeStatus(3L, 50L, ReportStatus.IN_TRIAGE));
        assertThat(bug.getStatus()).isEqualTo(ReportStatus.NEW);
    }

    @Test
    void changeStatus_developerOfTheGameMarksVerifiedBugFixed() {
        BugReport bug = bug(50L, tester, ReportStatus.VERIFIED);
        callerIs(developer);
        reportExists(bug);

        assertThat(service.changeStatus(1L, 50L, ReportStatus.FIXED).status()).isEqualTo(ReportStatus.FIXED);
    }

    @Test
    void changeStatus_developerCannotVerify() {
        BugReport bug = bug(50L, tester, ReportStatus.IN_TRIAGE);
        callerIs(developer);
        reportExists(bug);

        assertThrows(UnauthorizedActionException.class, () -> service.changeStatus(1L, 50L, ReportStatus.VERIFIED));
    }

    @Test
    void changeStatus_otherDeveloperCannotMarkFixed() {
        BugReport bug = bug(50L, tester, ReportStatus.VERIFIED);
        callerIs(otherDeveloper);
        reportExists(bug);

        assertThrows(UnauthorizedActionException.class, () -> service.changeStatus(2L, 50L, ReportStatus.FIXED));
    }

    @Test
    void changeStatus_duplicateNeedsTheDuplicateEndpoint() {
        BugReport bug = bug(50L, tester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        reportExists(bug);

        assertThrows(InvalidReportStateException.class,
                () -> service.changeStatus(5L, 50L, ReportStatus.DUPLICATE));
        assertThat(bug.getStatus()).isEqualTo(ReportStatus.IN_TRIAGE);
    }

    // --- duplicates ---

    @Test
    void markDuplicate_linksNewerReportToTheEarlierOne() {
        BugReport original = bug(50L, tester, ReportStatus.VERIFIED);
        BugReport copy = bug(51L, otherTester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        when(bugReportRepository.findById(51L)).thenReturn(Optional.of(copy));
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(original));

        ReportResponse response = service.markDuplicate(5L, 51L, 50L);

        assertThat(response.status()).isEqualTo(ReportStatus.DUPLICATE);
        assertThat(response.duplicateOfId()).isEqualTo(50L);
    }

    @Test
    void markDuplicate_earliestReportStaysTheOriginal() {
        // Arrange: the QA lead picks the newer report 51 as the original of the older report 50
        BugReport older = bug(50L, tester, ReportStatus.IN_TRIAGE);
        BugReport newer = bug(51L, otherTester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(older));
        when(bugReportRepository.findById(51L)).thenReturn(Optional.of(newer));

        // Act + Assert
        InvalidDuplicateException ex = assertThrows(InvalidDuplicateException.class,
                () -> service.markDuplicate(5L, 50L, 51L));
        assertThat(ex.getMessage()).contains("50 stays the original");
        assertThat(older.getStatus()).isEqualTo(ReportStatus.IN_TRIAGE);
    }

    @Test
    void markDuplicate_ofADuplicateLinksToTheFirstReport() {
        BugReport first = bug(50L, tester, ReportStatus.VERIFIED);
        BugReport second = bug(51L, otherTester, ReportStatus.IN_TRIAGE);
        second.markDuplicateOf(first);
        BugReport third = bug(52L, otherTester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        when(bugReportRepository.findById(52L)).thenReturn(Optional.of(third));
        when(bugReportRepository.findById(51L)).thenReturn(Optional.of(second));

        assertThat(service.markDuplicate(5L, 52L, 51L).duplicateOfId()).isEqualTo(50L);
    }

    @Test
    void markDuplicate_rejectsReportOfAnotherPlaytest() {
        Playtest otherPlaytest = TestData.openPlaytest(31L, build);
        BugReport elsewhere = TestData.bugReport(50L, TestData.feature(41L, otherPlaytest, FeatureType.LEVEL),
                tester, Severity.MAJOR, ReportStatus.VERIFIED);
        BugReport copy = bug(51L, otherTester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        when(bugReportRepository.findById(51L)).thenReturn(Optional.of(copy));
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(elsewhere));

        assertThrows(InvalidDuplicateException.class, () -> service.markDuplicate(5L, 51L, 50L));
    }

    @Test
    void markDuplicate_rejectsItself() {
        BugReport bug = bug(50L, tester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));

        assertThrows(InvalidDuplicateException.class, () -> service.markDuplicate(5L, 50L, 50L));
    }

    @Test
    void markDuplicate_rejectsRejectedOriginal() {
        BugReport rejected = bug(50L, tester, ReportStatus.REJECTED);
        BugReport copy = bug(51L, otherTester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        when(bugReportRepository.findById(51L)).thenReturn(Optional.of(copy));
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(rejected));

        assertThrows(InvalidDuplicateException.class, () -> service.markDuplicate(5L, 51L, 50L));
    }

    @Test
    void markDuplicate_onlyQaLead() {
        callerIs(tester);

        assertThrows(UnauthorizedActionException.class, () -> service.markDuplicate(3L, 51L, 50L));
    }

    @Test
    void markDuplicate_movesTheDuplicatesOfTheBugToTheNewOriginal() {
        // Arrange: 52 is already a duplicate of 51, then 51 turns out to be a duplicate of 50
        BugReport first = bug(50L, tester, ReportStatus.VERIFIED);
        BugReport second = bug(51L, otherTester, ReportStatus.IN_TRIAGE);
        BugReport third = bug(52L, otherTester, ReportStatus.IN_TRIAGE);
        third.markDuplicateOf(second);
        callerIs(qaLead);
        when(bugReportRepository.findById(51L)).thenReturn(Optional.of(second));
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(first));
        when(bugReportRepository.findByDuplicateOfIdOrderByIdAsc(51L)).thenReturn(List.of(third));

        // Act
        service.markDuplicate(5L, 51L, 50L);

        // Assert: no chain 52 -> 51 -> 50 is left, both point straight at 50
        assertThat(second.getDuplicateOf()).isSameAs(first);
        assertThat(third.getDuplicateOf()).isSameAs(first);
        assertThat(third.getStatus()).isEqualTo(ReportStatus.DUPLICATE);
        verify(auditService).record(qaLead, AuditRecordType.REPORT, 52L, "duplicateOf", 51L, 50L);
        verify(lockService, never()).claim(qaLead, third);
    }

    @Test
    void changeStatus_originalWithDuplicatesCanStillBeRejected() {
        BugReport original = bug(50L, tester, ReportStatus.IN_TRIAGE);
        BugReport copy = bug(51L, otherTester, ReportStatus.IN_TRIAGE);
        copy.markDuplicateOf(original);
        callerIs(qaLead);
        reportExists(original);

        ReportResponse response = service.changeStatus(5L, 50L, ReportStatus.REJECTED);

        assertThat(response.status()).isEqualTo(ReportStatus.REJECTED);
        assertThat(copy.getStatus()).isEqualTo(ReportStatus.DUPLICATE);
        assertThat(copy.getDuplicateOf()).isSameAs(original);
    }

    // --- severity ---

    @Test
    void changeSeverity_qaLeadCorrectsItDuringTriage() {
        BugReport bug = bug(50L, tester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));

        assertThat(service.changeSeverity(5L, 50L, Severity.MINOR).severity()).isEqualTo(Severity.MINOR);
    }

    @Test
    void changeSeverity_rejectedOnceVerified() {
        BugReport bug = bug(50L, tester, ReportStatus.VERIFIED);
        callerIs(qaLead);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));

        assertThrows(InvalidReportStateException.class, () -> service.changeSeverity(5L, 50L, Severity.CRITICAL));
        assertThat(bug.getSeverity()).isEqualTo(Severity.MAJOR);
    }

    @Test
    void changeSeverity_testerCannot() {
        callerIs(tester);

        assertThrows(UnauthorizedActionException.class, () -> service.changeSeverity(3L, 50L, Severity.CRITICAL));
    }

    // --- who sees what ---

    @Test
    void listReports_testerSeesOwnReportsAndConfirmedReportsOfOthers() {
        BugReport ownNew = bug(50L, tester, ReportStatus.NEW);
        BugReport othersVerified = bug(51L, otherTester, ReportStatus.VERIFIED);
        BugReport othersNew = bug(52L, otherTester, ReportStatus.NEW);
        FeedbackReport othersFeedback = new FeedbackReport(playtest, otherTester, 3, 3, "", TestData.NOW);
        ReflectionTestUtils.setField(othersFeedback, "id", 53L);
        callerIs(tester);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);
        when(reportRepository.findByPlaytestIdOrderBySubmittedAtAscIdAsc(30L))
                .thenReturn(List.of(ownNew, othersVerified, othersNew, othersFeedback));

        List<ReportResponse> visible = service.listReports(3L, 30L);

        assertThat(visible).extracting(ReportResponse::id).containsExactly(50L, 51L);
    }

    @Test
    void listReports_developerOfTheGameSeesEverything() {
        callerIs(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);
        when(reportRepository.findByPlaytestIdOrderBySubmittedAtAscIdAsc(30L))
                .thenReturn(List.of(bug(50L, tester, ReportStatus.NEW), bug(51L, otherTester, ReportStatus.REJECTED)));

        assertThat(service.listReports(1L, 30L)).hasSize(2);
    }

    @Test
    void getReport_testerCannotSeeUnverifiedReportOfAnotherTester() {
        callerIs(otherTester);
        reportExists(bug(50L, tester, ReportStatus.IN_TRIAGE));

        assertThrows(UnauthorizedActionException.class, () -> service.getReport(4L, 50L));
    }

    @Test
    void getReport_financeSeesAnyReport() {
        callerIs(finance);
        reportExists(bug(50L, tester, ReportStatus.NEW));

        assertThat(service.getReport(6L, 50L).id()).isEqualTo(50L);
    }

    // --- known issues ---

    @Test
    void listKnownIssues_mostSevereFirstWithTitleAndSeverityOnly() {
        BugReport minor = TestData.bugReport(50L, feature, tester, Severity.MINOR, ReportStatus.VERIFIED);
        BugReport critical = TestData.bugReport(51L, feature, tester, Severity.CRITICAL, ReportStatus.VERIFIED);
        when(buildRepository.existsById(20L)).thenReturn(true);
        when(bugReportRepository.findByPlaytestBuildIdAndStatus(20L, ReportStatus.VERIFIED))
                .thenReturn(List.of(minor, critical));

        List<KnownIssueResponse> issues = service.listKnownIssues(20L);

        assertThat(issues).containsExactly(new KnownIssueResponse("Bug 51", Severity.CRITICAL),
                new KnownIssueResponse("Bug 50", Severity.MINOR));
    }

    @Test
    void listKnownIssues_unknownBuild() {
        when(buildRepository.existsById(99L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.listKnownIssues(99L));
    }

    // --- area E: record lock and audit log ---

    @Test
    void changeStatus_qaLeadTakesTheLockAndTheChangeIsAudited() {
        BugReport bug = bug(50L, tester, ReportStatus.NEW);
        callerIs(qaLead);
        reportExists(bug);

        service.changeStatus(5L, 50L, ReportStatus.IN_TRIAGE);

        verify(lockService).claim(qaLead, bug);
        verify(auditService).record(qaLead, AuditRecordType.REPORT, 50L, "status", ReportStatus.NEW,
                ReportStatus.IN_TRIAGE);
    }

    @Test
    void changeStatus_refusedWhileAnotherQaLeadHoldsTheLock() {
        BugReport bug = bug(50L, tester, ReportStatus.NEW);
        callerIs(qaLead);
        reportExists(bug);
        when(lockService.claim(qaLead, bug)).thenThrow(new RecordLockedException("Report 50 is being triaged"));

        assertThrows(RecordLockedException.class, () -> service.changeStatus(5L, 50L, ReportStatus.IN_TRIAGE));
        assertThat(bug.getStatus()).isEqualTo(ReportStatus.NEW);
        verifyNoInteractions(auditService);
    }

    @Test
    void changeStatus_testerIsRefusedBeforeTheLockIsTouched() {
        BugReport bug = bug(50L, tester, ReportStatus.NEW);
        callerIs(tester);
        reportExists(bug);

        assertThrows(UnauthorizedActionException.class, () -> service.changeStatus(3L, 50L, ReportStatus.IN_TRIAGE));
        verifyNoInteractions(lockService, auditService);
    }

    @Test
    void changeStatus_developerMarkingFixedChecksTheLockWithoutTakingIt() {
        BugReport bug = bug(50L, tester, ReportStatus.VERIFIED);
        callerIs(developer);
        reportExists(bug);

        service.changeStatus(1L, 50L, ReportStatus.FIXED);

        verify(lockService).requireNotLockedByOther(developer, bug);
        verify(lockService, never()).claim(any(), any());
    }

    @Test
    void changeStatus_finalStatusReleasesTheLock() {
        BugReport bug = bug(50L, tester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        reportExists(bug);

        service.changeStatus(5L, 50L, ReportStatus.REJECTED);

        verify(lockService).release(bug);
    }

    @Test
    void changeStatus_nonFinalStatusKeepsTheLock() {
        BugReport bug = bug(50L, tester, ReportStatus.NEW);
        callerIs(qaLead);
        reportExists(bug);

        service.changeStatus(5L, 50L, ReportStatus.IN_TRIAGE);

        verify(lockService, never()).release(any());
    }

    @Test
    void changeSeverity_takesTheLockAndAuditsOldToNew() {
        BugReport bug = bug(50L, tester, ReportStatus.IN_TRIAGE);
        callerIs(qaLead);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));

        service.changeSeverity(5L, 50L, Severity.CRITICAL);

        verify(lockService).claim(qaLead, bug);
        verify(auditService).record(qaLead, AuditRecordType.REPORT, 50L, "severity", Severity.MAJOR,
                Severity.CRITICAL);
    }

    @Test
    void markDuplicate_auditsTheOriginalAndReleasesTheLock() {
        BugReport original = bug(50L, tester, ReportStatus.VERIFIED);
        BugReport copy = bug(51L, otherTester, ReportStatus.IN_TRIAGE);
        ReflectionTestUtils.setField(copy, "submittedAt", TestData.NOW.plusMinutes(5));
        callerIs(qaLead);
        when(bugReportRepository.findById(51L)).thenReturn(Optional.of(copy));
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(original));

        service.markDuplicate(5L, 51L, 50L);

        verify(lockService).claim(qaLead, copy);
        verify(auditService).record(qaLead, AuditRecordType.REPORT, 51L, "status", ReportStatus.IN_TRIAGE,
                "DUPLICATE of report 50");
        verify(lockService).release(copy);
    }

    @Test
    void getReport_readingNeverTouchesTheLock() {
        BugReport bug = bug(50L, tester, ReportStatus.NEW);
        callerIs(finance);
        reportExists(bug);

        service.getReport(6L, 50L);

        verifyNoInteractions(lockService);
    }
}
