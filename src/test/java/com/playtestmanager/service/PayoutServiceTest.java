package com.playtestmanager.service;

import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.TestData;
import com.playtestmanager.dto.PayoutResponse;
import com.playtestmanager.dto.RewardRequest;
import com.playtestmanager.dto.RewardRuleRequest;
import com.playtestmanager.dto.RewardRuleResponse;
import com.playtestmanager.dto.TokenOverviewResponse;
import com.playtestmanager.exception.FeatureBudgetExceededException;
import com.playtestmanager.exception.InvalidPayoutStateException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.exception.InvalidRewardRuleException;
import com.playtestmanager.exception.ReportNotEligibleException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.Payout;
import com.playtestmanager.model.PayoutStatus;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.model.RewardRuleType;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.Severity;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BugReportRepository;
import com.playtestmanager.repository.PayoutRepository;
import com.playtestmanager.repository.TestFeatureRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayoutServiceTest {

    @Mock
    PayoutRepository payoutRepository;
    @Mock
    BugReportRepository bugReportRepository;
    @Mock
    TestFeatureRepository featureRepository;
    @Mock
    PlaytestService playtestService;
    @Mock
    UserService userService;
    @Mock
    TokenLedgerService tokenLedgerService;
    @Mock
    AuditService auditService;

    PayoutService service;

    User developer = TestData.user(1L, Role.DEVELOPER);
    User otherDeveloper = TestData.user(2L, Role.DEVELOPER);
    User tester = TestData.user(3L, Role.TESTER);
    User qaLead = TestData.user(5L, Role.QA_LEAD);
    User finance = TestData.user(6L, Role.FINANCE);
    Build build = TestData.build(20L, TestData.game(10L, developer));

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TestData.NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new PayoutService(payoutRepository, bugReportRepository, featureRepository, playtestService,
                userService, tokenLedgerService, auditService, fixedClock);
    }

    private BugReport bug(Long id, Severity severity, ReportStatus status) {
        Playtest playtest = TestData.openPlaytest(30L, build);
        TestFeature feature = TestData.feature(40L, playtest, FeatureType.BOSS_FIGHT);
        return TestData.bugReport(id, feature, tester, severity, status);
    }

    private Payout payout(Long id, PayoutStatus status) {
        Payout payout = new Payout(bug(50L, Severity.CRITICAL, ReportStatus.VERIFIED), 200, TestData.NOW);
        ReflectionTestUtils.setField(payout, "id", id);
        if (status != PayoutStatus.PENDING) {
            payout.approve();
        }
        if (status == PayoutStatus.PAID) {
            payout.markPaid(TestData.NOW);
        }
        return payout;
    }

    // --- reward rule ---

    @Test
    void setRewardRule_ownerSwitchesDraftToFlat() {
        // Arrange
        Playtest draft = TestData.draftPlaytest(30L, build);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(draft);

        // Act
        RewardRuleResponse response = service.setRewardRule(1L, 30L,
                new RewardRuleRequest(RewardRuleType.FLAT, 50L, null, null, null));

        // Assert
        assertThat(response.type()).isEqualTo(RewardRuleType.FLAT);
        assertThat(response.criticalReward()).isEqualTo(50);
        assertThat(response.minorReward()).isEqualTo(50);
    }

    @Test
    void setRewardRule_ownerSetsCustomBounties() {
        Playtest draft = TestData.draftPlaytest(30L, build);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(draft);

        RewardRuleResponse response = service.setRewardRule(1L, 30L,
                new RewardRuleRequest(RewardRuleType.SEVERITY_BOUNTY, null, 300L, 100L, 10L));

        assertThat(response.criticalReward()).isEqualTo(300);
        assertThat(response.majorReward()).isEqualTo(100);
        assertThat(response.minorReward()).isEqualTo(10);
    }

    @Test
    void setRewardRule_rejectsDeveloperWhoDoesNotOwnTheGame() {
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(playtestService.requirePlaytest(30L)).thenReturn(TestData.draftPlaytest(30L, build));

        assertThrows(UnauthorizedActionException.class, () -> service.setRewardRule(2L, 30L,
                new RewardRuleRequest(RewardRuleType.FLAT, 50L, null, null, null)));
    }

    @Test
    void setRewardRule_rejectsOpenPlaytest() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(TestData.openPlaytest(30L, build));

        assertThrows(InvalidPlaytestStateException.class, () -> service.setRewardRule(1L, 30L,
                new RewardRuleRequest(RewardRuleType.FLAT, 50L, null, null, null)));
    }

    @Test
    void setRewardRule_rejectsMissingAmount() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(TestData.draftPlaytest(30L, build));

        assertThrows(InvalidRewardRuleException.class, () -> service.setRewardRule(1L, 30L,
                new RewardRuleRequest(RewardRuleType.SEVERITY_BOUNTY, null, 200L, null, 20L)));
    }

    @Test
    void setRewardRule_rejectsNegativeAmount() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(TestData.draftPlaytest(30L, build));

        assertThrows(InvalidRewardRuleException.class, () -> service.setRewardRule(1L, 30L,
                new RewardRuleRequest(RewardRuleType.FLAT, -5L, null, null, null)));
    }

    // --- creating payouts ---

    @Test
    void createPayout_verifiedBugGetsBountyForItsSeverity() {
        // Arrange
        BugReport bug = bug(50L, Severity.MAJOR, ReportStatus.VERIFIED);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));
        when(payoutRepository.save(any(Payout.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        PayoutResponse response = service.createPayout(6L, 50L);

        // Assert: standard bounty for a major bug is 80
        assertThat(response.tokens()).isEqualTo(80);
        assertThat(response.status()).isEqualTo(PayoutStatus.PENDING);
        assertThat(response.testerId()).isEqualTo(3L);
        assertThat(response.featureId()).isEqualTo(40L);
    }

    @Test
    void createPayout_locksThePlaytestBeforeReadingTheBug() {
        // Arrange
        BugReport bug = bug(50L, Severity.MAJOR, ReportStatus.VERIFIED);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));
        when(payoutRepository.save(any(Payout.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        service.createPayout(6L, 50L);

        // Assert: the lock comes first, so a playtest that is being closed is seen as closed
        InOrder order = inOrder(playtestService, bugReportRepository);
        order.verify(playtestService).lockPlaytestOfReport(50L);
        order.verify(bugReportRepository).findById(50L);
    }

    @ParameterizedTest
    @EnumSource(value = ReportStatus.class, names = {"FIXED", "CLOSED"})
    void createPayout_fixedOrClosedBugIsAlsoPaid(ReportStatus status) {
        BugReport bug = bug(50L, Severity.CRITICAL, status);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));
        when(payoutRepository.save(any(Payout.class))).thenAnswer(call -> call.getArgument(0));

        assertThat(service.createPayout(6L, 50L).tokens()).isEqualTo(200);
    }

    @Test
    void createPayout_usesFlatRuleWhenPlaytestHasOne() {
        BugReport bug = bug(50L, Severity.CRITICAL, ReportStatus.VERIFIED);
        ReflectionTestUtils.setField(bug.getPlaytest(), "rewardRuleType", RewardRuleType.FLAT);
        ReflectionTestUtils.setField(bug.getPlaytest(), "flatReward", 35L);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));
        when(payoutRepository.save(any(Payout.class))).thenAnswer(call -> call.getArgument(0));

        assertThat(service.createPayout(6L, 50L).tokens()).isEqualTo(35);
    }

    @ParameterizedTest
    @EnumSource(value = ReportStatus.class, names = {"NEW", "IN_TRIAGE", "DUPLICATE", "REJECTED", "NEEDS_INFO"})
    void createPayout_rejectsBugThatIsNotConfirmed(ReportStatus status) {
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug(50L, Severity.CRITICAL, status)));

        assertThrows(ReportNotEligibleException.class, () -> service.createPayout(6L, 50L));
        verify(payoutRepository, never()).save(any());
    }

    @Test
    void createPayout_rejectsBugThatAlreadyHasAPayout() {
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L))
                .thenReturn(Optional.of(bug(50L, Severity.CRITICAL, ReportStatus.VERIFIED)));
        when(payoutRepository.existsByBugReportId(50L)).thenReturn(true);

        assertThrows(ReportNotEligibleException.class, () -> service.createPayout(6L, 50L));
        verify(payoutRepository, never()).save(any());
    }

    @Test
    void createPayout_rejectsBugOfAClosedPlaytest() {
        // Arrange: the pot was already refunded, so this payout could never be paid
        Playtest closed = TestData.closedPlaytest(30L, build);
        TestFeature feature = TestData.feature(40L, closed, FeatureType.BOSS_FIGHT);
        BugReport bug = TestData.bugReport(50L, feature, tester, Severity.MAJOR, ReportStatus.VERIFIED);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));

        // Act + Assert
        assertThrows(InvalidPlaytestStateException.class, () -> service.createPayout(6L, 50L));
        verify(payoutRepository, never()).save(any());
    }

    @Test
    void createPayout_rejectsRewardBiggerThanWhatIsLeftAfterWaitingPayouts() {
        // Arrange: the boss fight pot has 800; 700 is already promised to a waiting payout
        BugReport bug = bug(50L, Severity.CRITICAL, ReportStatus.VERIFIED);
        Payout waiting = new Payout(bug(51L, Severity.CRITICAL, ReportStatus.VERIFIED), 700, TestData.NOW);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));
        when(payoutRepository.findByFeatureIdAndStatusNot(40L, PayoutStatus.PAID)).thenReturn(List.of(waiting));

        // Act + Assert: a critical bounty of 200 does not fit in the 100 that is left
        FeatureBudgetExceededException ex = assertThrows(FeatureBudgetExceededException.class,
                () -> service.createPayout(6L, 50L));
        assertThat(ex.getMessage()).contains("200").contains("100");
        verify(payoutRepository, never()).save(any());
    }

    @Test
    void createPayout_allowsRewardThatExactlyFillsTheRestOfThePot() {
        BugReport bug = bug(50L, Severity.CRITICAL, ReportStatus.VERIFIED);
        Payout waiting = new Payout(bug(51L, Severity.CRITICAL, ReportStatus.VERIFIED), 600, TestData.NOW);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(bugReportRepository.findById(50L)).thenReturn(Optional.of(bug));
        when(payoutRepository.findByFeatureIdAndStatusNot(40L, PayoutStatus.PAID)).thenReturn(List.of(waiting));
        when(payoutRepository.save(any(Payout.class))).thenAnswer(call -> call.getArgument(0));

        assertThat(service.createPayout(6L, 50L).tokens()).isEqualTo(200);
    }

    @Test
    void createPayout_rejectsUserWhoIsNotFinance() {
        when(userService.requireUser(5L)).thenReturn(qaLead);

        assertThrows(UnauthorizedActionException.class, () -> service.createPayout(5L, 50L));
        verify(bugReportRepository, never()).findById(anyLong());
    }

    // --- approving and paying ---

    @Test
    void approvePayout_pendingBecomesApproved() {
        when(userService.requireUser(6L)).thenReturn(finance);
        when(payoutRepository.findById(70L)).thenReturn(Optional.of(payout(70L, PayoutStatus.PENDING)));

        assertThat(service.approvePayout(6L, 70L).status()).isEqualTo(PayoutStatus.APPROVED);
    }

    @Test
    void approvePayout_rejectsPayoutThatIsAlreadyApproved() {
        when(userService.requireUser(6L)).thenReturn(finance);
        when(payoutRepository.findById(70L)).thenReturn(Optional.of(payout(70L, PayoutStatus.APPROVED)));

        assertThrows(InvalidPayoutStateException.class, () -> service.approvePayout(6L, 70L));
    }

    @Test
    void payPayout_movesTokensThroughTheLedger() {
        // Arrange
        when(userService.requireUser(6L)).thenReturn(finance);
        when(payoutRepository.findById(70L)).thenReturn(Optional.of(payout(70L, PayoutStatus.APPROVED)));

        // Act
        PayoutResponse response = service.payPayout(6L, 70L);

        // Assert
        ArgumentCaptor<RewardRequest> captor = ArgumentCaptor.forClass(RewardRequest.class);
        verify(tokenLedgerService).payReward(eq(6L), eq(40L), captor.capture());
        assertThat(captor.getValue().testerId()).isEqualTo(3L);
        assertThat(captor.getValue().tokens()).isEqualTo(200L);
        assertThat(response.status()).isEqualTo(PayoutStatus.PAID);
        assertThat(response.paidAt()).isEqualTo(TestData.NOW);
    }

    @Test
    void payPayout_rejectsPayoutThatIsNotApproved() {
        when(userService.requireUser(6L)).thenReturn(finance);
        when(payoutRepository.findById(70L)).thenReturn(Optional.of(payout(70L, PayoutStatus.PENDING)));

        assertThrows(InvalidPayoutStateException.class, () -> service.payPayout(6L, 70L));
        verify(tokenLedgerService, never()).payReward(anyLong(), anyLong(), any());
    }

    @Test
    void payPayout_rejectsPayingTwice() {
        when(userService.requireUser(6L)).thenReturn(finance);
        when(payoutRepository.findById(70L)).thenReturn(Optional.of(payout(70L, PayoutStatus.PAID)));

        assertThrows(InvalidPayoutStateException.class, () -> service.payPayout(6L, 70L));
        verify(tokenLedgerService, never()).payReward(anyLong(), anyLong(), any());
    }

    @Test
    void payPayout_staysApprovedWhenFeatureBudgetIsTooSmall() {
        Payout payout = payout(70L, PayoutStatus.APPROVED);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(payoutRepository.findById(70L)).thenReturn(Optional.of(payout));
        when(tokenLedgerService.payReward(eq(6L), eq(40L), any()))
                .thenThrow(new FeatureBudgetExceededException("Boss fight", 200, 100));

        assertThrows(FeatureBudgetExceededException.class, () -> service.payPayout(6L, 70L));
        assertThat(payout.getStatus()).isEqualTo(PayoutStatus.APPROVED);
    }

    @Test
    void approvePayout_rejectsUserWhoIsNotFinance() {
        when(userService.requireUser(1L)).thenReturn(developer);

        assertThrows(UnauthorizedActionException.class, () -> service.approvePayout(1L, 70L));
    }

    // --- token overview ---

    @Test
    void getTokenOverview_addsUpPaidPendingAndLeftPerFeature() {
        // Arrange: boss fight pot 800, 200 paid, one payout of 80 waiting. Tutorial pot 300, untouched.
        Playtest playtest = TestData.openPlaytest(30L, build);
        TestFeature boss = TestData.feature(40L, playtest, FeatureType.BOSS_FIGHT);
        TestFeature tutorial = TestData.feature(41L, playtest, FeatureType.TUTORIAL);
        boss.payOut(200);
        Payout paid = new Payout(TestData.bugReport(50L, boss, tester, Severity.CRITICAL, ReportStatus.VERIFIED),
                200, TestData.NOW);
        paid.approve();
        paid.markPaid(TestData.NOW);
        Payout waiting = new Payout(TestData.bugReport(51L, boss, tester, Severity.MAJOR, ReportStatus.VERIFIED),
                80, TestData.NOW);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);
        when(payoutRepository.findByFeaturePlaytestIdOrderByIdAsc(30L)).thenReturn(List.of(paid, waiting));
        when(featureRepository.findByPlaytestIdOrderByIdAsc(30L)).thenReturn(List.of(boss, tutorial));

        // Act
        TokenOverviewResponse overview = service.getTokenOverview(30L);

        // Assert: left = (800 - 200) + 300 = 900; pending is still inside "left"
        assertThat(overview.paid()).isEqualTo(200);
        assertThat(overview.pending()).isEqualTo(80);
        assertThat(overview.left()).isEqualTo(900);
        assertThat(overview.features()).hasSize(2);
        assertThat(overview.features().get(0).pending()).isEqualTo(80);
        assertThat(overview.features().get(0).left()).isEqualTo(600);
        assertThat(overview.features().get(1).pending()).isZero();
    }

    @Test
    void getTokenOverview_draftIsNotFundedYet() {
        Playtest draft = TestData.draftPlaytest(30L, build);
        when(playtestService.requirePlaytest(30L)).thenReturn(draft);
        when(payoutRepository.findByFeaturePlaytestIdOrderByIdAsc(30L)).thenReturn(List.of());
        when(featureRepository.findByPlaytestIdOrderByIdAsc(30L)).thenReturn(List.of());

        TokenOverviewResponse overview = service.getTokenOverview(30L);

        assertThat(overview.funded()).isZero();
        assertThat(overview.features()).isEmpty();
    }

    // --- area E: audit log ---

    @Test
    void approvePayout_isWrittenToTheAuditLog() {
        when(userService.requireUser(6L)).thenReturn(finance);
        when(payoutRepository.findById(70L)).thenReturn(Optional.of(payout(70L, PayoutStatus.PENDING)));

        service.approvePayout(6L, 70L);

        verify(auditService).record(finance, AuditRecordType.PAYOUT, 70L, "status", PayoutStatus.PENDING,
                PayoutStatus.APPROVED);
    }

    @Test
    void setRewardRule_isWrittenToTheAuditLogOldToNew() {
        Playtest draft = TestData.draftPlaytest(30L, build);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(draft);

        service.setRewardRule(1L, 30L, new RewardRuleRequest(RewardRuleType.FLAT, 50L, null, null, null));

        verify(auditService).record(developer, AuditRecordType.PLAYTEST, 30L, "rewardRule",
                "SEVERITY_BOUNTY 200/80/20", "FLAT 50");
    }

    @Test
    void setRewardRule_refusedChangeIsNotAudited() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(TestData.openPlaytest(30L, build));

        assertThrows(InvalidPlaytestStateException.class, () -> service.setRewardRule(1L, 30L,
                new RewardRuleRequest(RewardRuleType.FLAT, 50L, null, null, null)));
        verify(auditService, never()).record(any(), any(), anyLong(), any(), any(), any());
    }
}
