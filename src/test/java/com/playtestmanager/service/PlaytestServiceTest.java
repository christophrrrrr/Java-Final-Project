package com.playtestmanager.service;

import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.TestData;
import com.playtestmanager.dto.FeatureRequest;
import com.playtestmanager.dto.FeatureResponse;
import com.playtestmanager.dto.PlaytestRequest;
import com.playtestmanager.dto.PlaytestResponse;
import com.playtestmanager.exception.InsufficientTokensException;
import com.playtestmanager.exception.InvalidDateRangeException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.exception.PlaytestClosedException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.PayoutStatus;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.PlaytestStatus;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.PayoutRepository;
import com.playtestmanager.repository.PlaytestRepository;
import com.playtestmanager.repository.TestFeatureRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaytestServiceTest {

    @Mock
    PlaytestRepository playtestRepository;
    @Mock
    BuildRepository buildRepository;
    @Mock
    TestFeatureRepository featureRepository;
    @Mock
    PayoutRepository payoutRepository;
    @Mock
    UserService userService;
    @Mock
    TokenLedgerService tokenLedgerService;
    @Mock
    AuditService auditService;

    @InjectMocks
    PlaytestService playtestService;

    User developer = TestData.user(1L, Role.DEVELOPER);
    User otherDeveloper = TestData.user(2L, Role.DEVELOPER);
    Build build = TestData.build(20L, TestData.game(10L, developer));

    LocalDate start = LocalDate.of(2026, 12, 1);

    private PlaytestRequest request(LocalDate startDate, LocalDate endDate) {
        return new PlaytestRequest("Level 2 playtest", startDate, endDate);
    }

    // --- create ---

    @Test
    void createPlaytest_savesDraftWithoutCost() {
        // Arrange
        when(userService.requireUser(1L)).thenReturn(developer);
        when(buildRepository.findById(20L)).thenReturn(Optional.of(build));
        when(playtestRepository.save(any(Playtest.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        PlaytestResponse response = playtestService.createPlaytest(1L, 20L, request(start, start.plusDays(14)));

        // Assert
        assertThat(response.status()).isEqualTo(PlaytestStatus.DRAFT);
        assertThat(response.tokenCost()).isZero();
        assertThat(response.gameId()).isEqualTo(10L);
    }

    @Test
    void createPlaytest_allowsOneDayPlaytest() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(buildRepository.findById(20L)).thenReturn(Optional.of(build));
        when(playtestRepository.save(any(Playtest.class))).thenAnswer(call -> call.getArgument(0));

        PlaytestResponse response = playtestService.createPlaytest(1L, 20L, request(start, start));

        assertThat(response.startDate()).isEqualTo(response.endDate());
    }

    @Test
    void createPlaytest_rejectsEndDateBeforeStartDate() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(buildRepository.findById(20L)).thenReturn(Optional.of(build));

        assertThrows(InvalidDateRangeException.class,
                () -> playtestService.createPlaytest(1L, 20L, request(start, start.minusDays(1))));
        verify(playtestRepository, never()).save(any());
    }

    @Test
    void createPlaytest_rejectsDeveloperWhoDoesNotOwnGame() {
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(buildRepository.findById(20L)).thenReturn(Optional.of(build));

        assertThrows(UnauthorizedActionException.class,
                () -> playtestService.createPlaytest(2L, 20L, request(start, start.plusDays(7))));
        verify(playtestRepository, never()).save(any());
    }

    @Test
    void createPlaytest_unknownBuild_throwsNotFound() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(buildRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> playtestService.createPlaytest(1L, 99L, request(start, start.plusDays(7))));
    }

    // --- features ---

    @Test
    void addFeature_costComesFromFeatureTypeAndAddsUp() {
        // Arrange
        Playtest draft = TestData.draftPlaytest(30L, build);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(draft));
        when(featureRepository.save(any(TestFeature.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        FeatureResponse boss = playtestService.addFeature(1L, 30L,
                new FeatureRequest("The Drowned Warden", FeatureType.BOSS_FIGHT));
        FeatureResponse menus = playtestService.addFeature(1L, 30L,
                new FeatureRequest("Settings menu", FeatureType.UI_AND_MENUS));

        // Assert
        assertThat(boss.tokenCost()).isEqualTo(800);
        assertThat(menus.tokenCost()).isEqualTo(200);
        assertThat(boss.tokensLeft()).isEqualTo(800);
        assertThat(draft.getTokenCost()).isEqualTo(1000);
    }

    @Test
    void addFeature_rejectsPlaytestThatIsAlreadyOpen() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(TestData.openPlaytest(30L, build)));

        assertThrows(InvalidPlaytestStateException.class, () -> playtestService.addFeature(1L, 30L,
                new FeatureRequest("Boss", FeatureType.BOSS_FIGHT)));
        verify(featureRepository, never()).save(any());
    }

    @Test
    void addFeature_rejectsDeveloperWhoDoesNotOwnGame() {
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(TestData.draftPlaytest(30L, build)));

        assertThrows(UnauthorizedActionException.class, () -> playtestService.addFeature(2L, 30L,
                new FeatureRequest("Boss", FeatureType.BOSS_FIGHT)));
        verify(featureRepository, never()).save(any());
    }

    // --- open ---

    @Test
    void openPlaytest_paysForFeaturesAndOpens() {
        // Arrange
        Playtest draft = TestData.draftPlaytest(30L, build);
        draft.addFeatureCost(1300);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(draft));

        // Act
        PlaytestResponse response = playtestService.openPlaytest(1L, 30L);

        // Assert
        assertThat(response.status()).isEqualTo(PlaytestStatus.OPEN);
        verify(tokenLedgerService).fundPlaytest(developer, draft);
    }

    @Test
    void openPlaytest_rejectsPlaytestWithoutFeatures() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(TestData.draftPlaytest(30L, build)));

        assertThrows(InvalidPlaytestStateException.class, () -> playtestService.openPlaytest(1L, 30L));
        verify(tokenLedgerService, never()).fundPlaytest(any(), any());
    }

    @Test
    void openPlaytest_staysDraftWhenDeveloperCannotPay() {
        Playtest draft = TestData.draftPlaytest(30L, build);
        draft.addFeatureCost(1500);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(draft));
        doThrow(new InsufficientTokensException(1500, 400)).when(tokenLedgerService).fundPlaytest(developer, draft);

        assertThrows(InsufficientTokensException.class, () -> playtestService.openPlaytest(1L, 30L));
        assertThat(draft.isDraft()).isTrue();
    }

    @Test
    void openPlaytest_rejectsPlaytestThatIsAlreadyOpen() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(TestData.openPlaytest(30L, build)));

        assertThrows(InvalidPlaytestStateException.class, () -> playtestService.openPlaytest(1L, 30L));
        verify(tokenLedgerService, never()).fundPlaytest(any(), any());
    }

    // --- close ---

    @Test
    void closePlaytest_openPlaytestRefundsLeftoverTokens() {
        Playtest playtest = TestData.openPlaytest(30L, build);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(playtest));

        PlaytestResponse response = playtestService.closePlaytest(1L, 30L);

        assertThat(response.status()).isEqualTo(PlaytestStatus.CLOSED);
        verify(tokenLedgerService).refundPlaytest(playtest);
    }

    @Test
    void closePlaytest_rejectsWhilePayoutsAreWaiting() {
        // Arrange: one payout is still PENDING or APPROVED
        Playtest playtest = TestData.openPlaytest(30L, build);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(playtest));
        when(payoutRepository.countByFeaturePlaytestIdAndStatusNot(30L, PayoutStatus.PAID)).thenReturn(1L);

        // Act + Assert
        InvalidPlaytestStateException ex = assertThrows(InvalidPlaytestStateException.class,
                () -> playtestService.closePlaytest(1L, 30L));
        assertThat(ex.getMessage()).contains("1 payout(s) waiting");
        assertThat(playtest.isOpen()).isTrue();
        verify(tokenLedgerService, never()).refundPlaytest(any());
    }

    @Test
    void closePlaytest_draftClosesWithoutRefund() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(TestData.draftPlaytest(30L, build)));

        PlaytestResponse response = playtestService.closePlaytest(1L, 30L);

        assertThat(response.status()).isEqualTo(PlaytestStatus.CLOSED);
        verify(tokenLedgerService, never()).refundPlaytest(any());
    }

    @Test
    void closePlaytest_rejectsPlaytestThatIsAlreadyClosed() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(TestData.closedPlaytest(30L, build)));

        assertThrows(PlaytestClosedException.class, () -> playtestService.closePlaytest(1L, 30L));
        verify(tokenLedgerService, never()).refundPlaytest(any());
    }

    @Test
    void closePlaytest_rejectsDeveloperWhoDoesNotOwnGame() {
        Playtest playtest = TestData.openPlaytest(30L, build);
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(playtestRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(playtest));

        assertThrows(UnauthorizedActionException.class, () -> playtestService.closePlaytest(2L, 30L));
        assertThat(playtest.isOpen()).isTrue();
        verify(tokenLedgerService, never()).refundPlaytest(any());
    }

    // --- for other areas ---

    @Test
    void requireOpenPlaytest_returnsOpenPlaytest() {
        Playtest playtest = TestData.openPlaytest(30L, build);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(playtest));

        assertThat(playtestService.requireOpenPlaytest(30L)).isSameAs(playtest);
    }

    @Test
    void requireOpenPlaytest_rejectsDraft() {
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(TestData.draftPlaytest(30L, build)));

        assertThrows(InvalidPlaytestStateException.class, () -> playtestService.requireOpenPlaytest(30L));
    }

    @Test
    void listPlaytests_unknownBuild_throwsNotFound() {
        when(buildRepository.existsById(99L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> playtestService.listPlaytests(99L));
    }

    // --- area E: audit log ---

    @Test
    void addFeature_budgetChangeIsWrittenToTheAuditLog() {
        Playtest draft = TestData.draftPlaytest(30L, build);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(draft));
        when(featureRepository.save(any(TestFeature.class))).thenAnswer(call -> call.getArgument(0));

        playtestService.addFeature(1L, 30L, new FeatureRequest("The Drowned Warden", FeatureType.BOSS_FIGHT));

        verify(auditService).record(developer, AuditRecordType.PLAYTEST, 30L, "budget", 0L, 800L);
    }
}
