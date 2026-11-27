package com.playtestmanager.service;

import com.playtestmanager.TestData;
import com.playtestmanager.dto.RewardRequest;
import com.playtestmanager.dto.TransactionResponse;
import com.playtestmanager.dto.WalletResponse;
import com.playtestmanager.exception.FeatureBudgetExceededException;
import com.playtestmanager.exception.InsufficientTokensException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.exception.InvalidRewardException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.TokenTransaction;
import com.playtestmanager.model.TransactionType;
import com.playtestmanager.model.User;
import com.playtestmanager.model.Wallet;
import com.playtestmanager.repository.TestFeatureRepository;
import com.playtestmanager.repository.TokenTransactionRepository;
import com.playtestmanager.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class TokenLedgerServiceTest {

    @Mock
    WalletRepository walletRepository;
    @Mock
    TokenTransactionRepository transactionRepository;
    @Mock
    TestFeatureRepository featureRepository;
    @Mock
    UserService userService;

    TokenLedgerService ledger;

    User developer = TestData.user(1L, Role.DEVELOPER);
    User tester = TestData.user(3L, Role.TESTER);
    User qaLead = TestData.user(5L, Role.QA_LEAD);
    User finance = TestData.user(6L, Role.FINANCE);
    Build build = TestData.build(20L, TestData.game(10L, developer));

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TestData.NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        ledger = new TokenLedgerService(walletRepository, transactionRepository, featureRepository, userService,
                fixedClock);
    }

    private void transactionsAreSaved() {
        when(transactionRepository.save(any(TokenTransaction.class))).thenAnswer(call -> call.getArgument(0));
    }

    private TokenTransaction savedTransaction() {
        ArgumentCaptor<TokenTransaction> captor = ArgumentCaptor.forClass(TokenTransaction.class);
        verify(transactionRepository).save(captor.capture());
        return captor.getValue();
    }

    // --- buying and cashing out ---

    @Test
    void buyTokens_addsTokensAndRecordsEuroPrice() {
        // Arrange
        Wallet wallet = TestData.wallet(developer, 100);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));
        transactionsAreSaved();

        // Act
        TransactionResponse response = ledger.buyTokens(1L, 500);

        // Assert
        assertThat(wallet.getBalance()).isEqualTo(600);
        assertThat(response.type()).isEqualTo(TransactionType.PURCHASE);
        assertThat(response.toUserId()).isEqualTo(1L);
        assertThat(response.euroAmount()).isEqualByComparingTo("50.00");
        assertThat(response.createdAt()).isEqualTo(TestData.NOW);
    }

    @Test
    void buyTokens_createsWalletOnFirstPurchase() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(walletRepository.save(any(Wallet.class))).thenAnswer(call -> call.getArgument(0));
        transactionsAreSaved();

        ledger.buyTokens(1L, 300);

        ArgumentCaptor<Wallet> captor = ArgumentCaptor.forClass(Wallet.class);
        verify(walletRepository).save(captor.capture());
        assertThat(captor.getValue().getBalance()).isEqualTo(300);
    }

    @Test
    void buyTokens_rejectsUserWhoIsNotDeveloper() {
        when(userService.requireUser(3L)).thenReturn(tester);

        assertThrows(UnauthorizedActionException.class, () -> ledger.buyTokens(3L, 500));
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void cashOut_takesTokensAndRecordsEuros() {
        Wallet wallet = TestData.wallet(tester, 280);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(walletRepository.findByUserId(3L)).thenReturn(Optional.of(wallet));
        transactionsAreSaved();

        TransactionResponse response = ledger.cashOut(3L, 200);

        assertThat(wallet.getBalance()).isEqualTo(80);
        assertThat(response.type()).isEqualTo(TransactionType.CASH_OUT);
        assertThat(response.fromUserId()).isEqualTo(3L);
        assertThat(response.euroAmount()).isEqualByComparingTo("20.00");
    }

    @Test
    void cashOut_rejectsMoreThanTheBalance() {
        Wallet wallet = TestData.wallet(tester, 50);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(walletRepository.findByUserId(3L)).thenReturn(Optional.of(wallet));

        InsufficientTokensException ex = assertThrows(InsufficientTokensException.class,
                () -> ledger.cashOut(3L, 51));

        assertThat(ex.getMessage()).contains("needs 51").contains("has 50");
        assertThat(wallet.getBalance()).isEqualTo(50);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void cashOut_rejectsUserWhoIsNotTester() {
        when(userService.requireUser(1L)).thenReturn(developer);

        assertThrows(UnauthorizedActionException.class, () -> ledger.cashOut(1L, 10));
    }

    @Test
    void getWallet_userWithoutWalletHasZeroBalance() {
        when(userService.requireUser(5L)).thenReturn(qaLead);
        when(walletRepository.findByUserId(5L)).thenReturn(Optional.empty());

        WalletResponse response = ledger.getWallet(5L);

        assertThat(response.balance()).isZero();
        assertThat(response.euroValue()).isEqualByComparingTo("0.00");
        verify(walletRepository, never()).save(any());
    }

    // --- funding a playtest ---

    @Test
    void fundPlaytest_takesTotalFeatureCostFromDeveloper() {
        Playtest playtest = TestData.draftPlaytest(30L, build);
        playtest.addFeatureCost(1300);
        Wallet wallet = TestData.wallet(developer, 2000);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));

        ledger.fundPlaytest(developer, playtest);

        assertThat(wallet.getBalance()).isEqualTo(700);
        TokenTransaction saved = savedTransaction();
        assertThat(saved.getType()).isEqualTo(TransactionType.FUND_PLAYTEST);
        assertThat(saved.getTokens()).isEqualTo(1300);
        assertThat(saved.getPlaytest()).isSameAs(playtest);
    }

    @Test
    void fundPlaytest_rejectsWhenWalletIsTooSmall() {
        Playtest playtest = TestData.draftPlaytest(30L, build);
        playtest.addFeatureCost(1500);
        Wallet wallet = TestData.wallet(developer, 1499);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));

        assertThrows(InsufficientTokensException.class, () -> ledger.fundPlaytest(developer, playtest));
        assertThat(wallet.getBalance()).isEqualTo(1499);
        verify(transactionRepository, never()).save(any());
    }

    // --- rewards ---

    @Test
    void payReward_movesTokensFromFeaturePotToTester() {
        // Arrange
        TestFeature feature = TestData.feature(40L, TestData.openPlaytest(30L, build), FeatureType.BOSS_FIGHT);
        Wallet testerWallet = TestData.wallet(tester, 0);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(featureRepository.findById(40L)).thenReturn(Optional.of(feature));
        when(walletRepository.findByUserId(3L)).thenReturn(Optional.of(testerWallet));
        transactionsAreSaved();

        // Act
        TransactionResponse response = ledger.payReward(6L, 40L, new RewardRequest(3L, 200L, "Crash on phase 2"));

        // Assert
        assertThat(testerWallet.getBalance()).isEqualTo(200);
        assertThat(feature.getTokensPaid()).isEqualTo(200);
        assertThat(feature.getTokensLeft()).isEqualTo(600);
        assertThat(response.type()).isEqualTo(TransactionType.REWARD);
        assertThat(response.featureId()).isEqualTo(40L);
        assertThat(response.playtestId()).isEqualTo(30L);
    }

    @Test
    void payReward_allowsPayingExactlyWhatIsLeft() {
        TestFeature feature = TestData.feature(40L, TestData.openPlaytest(30L, build), FeatureType.UI_AND_MENUS);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(featureRepository.findById(40L)).thenReturn(Optional.of(feature));
        when(walletRepository.findByUserId(3L)).thenReturn(Optional.of(TestData.wallet(tester, 0)));
        transactionsAreSaved();

        ledger.payReward(6L, 40L, new RewardRequest(3L, 200L, null));

        assertThat(feature.getTokensLeft()).isZero();
    }

    @Test
    void payReward_rejectsMoreThanTheFeatureHasLeft() {
        TestFeature feature = TestData.feature(40L, TestData.openPlaytest(30L, build), FeatureType.UI_AND_MENUS);
        feature.payOut(150);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(featureRepository.findById(40L)).thenReturn(Optional.of(feature));

        FeatureBudgetExceededException ex = assertThrows(FeatureBudgetExceededException.class,
                () -> ledger.payReward(6L, 40L, new RewardRequest(3L, 51L, null)));

        assertThat(ex.getMessage()).contains("51 tokens").contains("50 tokens left");
        assertThat(feature.getTokensPaid()).isEqualTo(150);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void payReward_rejectsUserWhoIsNotFinance() {
        when(userService.requireUser(5L)).thenReturn(qaLead);

        assertThrows(UnauthorizedActionException.class,
                () -> ledger.payReward(5L, 40L, new RewardRequest(3L, 10L, null)));
        verify(featureRepository, never()).findById(any());
    }

    @Test
    void payReward_rejectsRecipientWhoIsNotTester() {
        TestFeature feature = TestData.feature(40L, TestData.openPlaytest(30L, build), FeatureType.LEVEL);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(featureRepository.findById(40L)).thenReturn(Optional.of(feature));

        assertThrows(InvalidRewardException.class,
                () -> ledger.payReward(6L, 40L, new RewardRequest(1L, 10L, null)));
        assertThat(feature.getTokensPaid()).isZero();
    }

    @Test
    void payReward_rejectsFeatureOfClosedPlaytest() {
        TestFeature feature = TestData.feature(40L, TestData.closedPlaytest(30L, build), FeatureType.LEVEL);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(featureRepository.findById(40L)).thenReturn(Optional.of(feature));

        assertThrows(InvalidPlaytestStateException.class,
                () -> ledger.payReward(6L, 40L, new RewardRequest(3L, 10L, null)));
    }

    // --- refund on close ---

    @Test
    void refundPlaytest_givesLeftoverOfEveryFeatureBackToDeveloper() {
        // Arrange: 800 + 500 funded, 200 paid out, so 1100 should come back
        Playtest playtest = TestData.openPlaytest(30L, build);
        TestFeature boss = TestData.feature(40L, playtest, FeatureType.BOSS_FIGHT);
        TestFeature level = TestData.feature(41L, playtest, FeatureType.LEVEL);
        boss.payOut(200);
        Wallet developerWallet = TestData.wallet(developer, 700);
        when(featureRepository.findByPlaytestIdOrderByIdAsc(30L)).thenReturn(List.of(boss, level));
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(developerWallet));

        // Act
        long refunded = ledger.refundPlaytest(playtest);

        // Assert
        assertThat(refunded).isEqualTo(1100);
        assertThat(developerWallet.getBalance()).isEqualTo(1800);
        assertThat(boss.getTokensLeft()).isZero();
        assertThat(level.getTokensLeft()).isZero();
        assertThat(boss.getTokenCost()).isEqualTo(boss.getTokensPaid() + boss.getTokensRefunded());
        TokenTransaction saved = savedTransaction();
        assertThat(saved.getType()).isEqualTo(TransactionType.REFUND);
        assertThat(saved.getTokens()).isEqualTo(1100);
    }

    @Test
    void refundPlaytest_everythingPaidOut_recordsNoTransaction() {
        Playtest playtest = TestData.openPlaytest(30L, build);
        TestFeature menus = TestData.feature(40L, playtest, FeatureType.UI_AND_MENUS);
        menus.payOut(200);
        when(featureRepository.findByPlaytestIdOrderByIdAsc(30L)).thenReturn(List.of(menus));

        long refunded = ledger.refundPlaytest(playtest);

        assertThat(refunded).isZero();
        verify(transactionRepository, never()).save(any());
    }
}
