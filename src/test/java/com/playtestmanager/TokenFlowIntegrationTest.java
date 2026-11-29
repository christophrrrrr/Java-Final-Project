package com.playtestmanager;

import com.playtestmanager.dto.FeatureResponse;
import com.playtestmanager.dto.RewardRequest;
import com.playtestmanager.exception.FeatureBudgetExceededException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.TransactionType;
import com.playtestmanager.model.User;
import com.playtestmanager.model.Wallet;
import com.playtestmanager.repository.PlaytestRepository;
import com.playtestmanager.repository.TestFeatureRepository;
import com.playtestmanager.repository.TokenTransactionRepository;
import com.playtestmanager.repository.UserRepository;
import com.playtestmanager.repository.WalletRepository;
import com.playtestmanager.service.PlaytestService;
import com.playtestmanager.service.TokenLedgerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Runs the token flow against the real H2 database (with the sample data) and checks that the money adds up:
 * every wallet equals what it received minus what it sent, and every playtest pot equals what went in minus
 * what was paid out and refunded. Each test is rolled back afterwards.
 */
@SpringBootTest
@Transactional
class TokenFlowIntegrationTest {

    @Autowired
    PlaytestService playtestService;
    @Autowired
    TokenLedgerService ledger;
    @Autowired
    UserRepository userRepository;
    @Autowired
    WalletRepository walletRepository;
    @Autowired
    PlaytestRepository playtestRepository;
    @Autowired
    TestFeatureRepository featureRepository;
    @Autowired
    TokenTransactionRepository transactionRepository;

    private User user(String username) {
        return userRepository.findByUsername(username).orElseThrow();
    }

    private long balance(String username) {
        return walletRepository.findByUserId(user(username).getId()).map(Wallet::getBalance).orElse(0L);
    }

    private Playtest playtest(String title) {
        return playtestRepository.findAll().stream().filter(p -> p.getTitle().equals(title)).findFirst().orElseThrow();
    }

    private void assertMoneyAddsUp() {
        for (Wallet wallet : walletRepository.findAll()) {
            Long userId = wallet.getUser().getId();
            assertThat(wallet.getBalance())
                    .as("wallet of user %d", userId)
                    .isEqualTo(transactionRepository.sumReceived(userId) - transactionRepository.sumSent(userId));
        }
        for (Playtest playtest : playtestRepository.findAll()) {
            long in = transactionRepository.sumForPlaytest(playtest.getId(), TransactionType.FUND_PLAYTEST);
            long out = transactionRepository.sumForPlaytest(playtest.getId(), TransactionType.REWARD)
                    + transactionRepository.sumForPlaytest(playtest.getId(), TransactionType.REFUND);
            long stillInPot = featureRepository.findByPlaytestIdOrderByIdAsc(playtest.getId()).stream()
                    .filter(f -> !playtest.isDraft())
                    .mapToLong(TestFeature::getTokensLeft)
                    .sum();
            assertThat(in - out).as("pot of playtest %s", playtest.getTitle()).isEqualTo(stillInPot);
        }
    }

    @Test
    void sampleData_moneyAddsUp() {
        assertThat(balance("alex.dev")).isEqualTo(2000);
        assertThat(balance("sam.dev")).isEqualTo(1500);
        assertThat(balance("tina.tester")).isEqualTo(200);
        assertMoneyAddsUp();
    }

    @Test
    void fullFlow_openRewardCashOutAndClose_moneyAddsUp() {
        User alex = user("alex.dev");
        User tina = user("tina.tester");
        User fiona = user("fiona.finance");
        Playtest bossDraft = playtest("Boss fight playtest");
        Long bossFeature = featureRepository.findByPlaytestIdOrderByIdAsc(bossDraft.getId()).get(0).getId();

        // Alex opens the draft: 800 tokens leave his wallet
        playtestService.openPlaytest(alex.getId(), bossDraft.getId());
        assertThat(balance("alex.dev")).isEqualTo(1200);

        // Finance pays Tina 300 for a bug in the boss fight, Tina cashes out 250
        ledger.payReward(fiona.getId(), bossFeature, new RewardRequest(tina.getId(), 300L, "Boss gets stuck in wall"));
        ledger.cashOut(tina.getId(), 250);
        assertThat(balance("tina.tester")).isEqualTo(250);

        // A reward bigger than what is left (500) is refused
        assertThrows(FeatureBudgetExceededException.class, () ->
                ledger.payReward(fiona.getId(), bossFeature, new RewardRequest(tina.getId(), 501L, null)));

        // Alex closes it: the 500 that was not paid out comes back
        playtestService.closePlaytest(alex.getId(), bossDraft.getId());
        assertThat(balance("alex.dev")).isEqualTo(1700);
        FeatureResponse feature = playtestService.listFeatures(bossDraft.getId()).get(0);
        assertThat(feature.tokensPaid() + feature.tokensRefunded()).isEqualTo(feature.tokenCost());

        assertMoneyAddsUp();
    }

    @Test
    void closePlaytest_withPendingPayout_isRefusedAndNothingMoves() {
        // The sample beta has a pending payout for the typo bug
        User sam = user("sam.dev");
        Playtest beta = playtest("Closed beta round 1");
        long before = balance("sam.dev");

        assertThrows(InvalidPlaytestStateException.class,
                () -> playtestService.closePlaytest(sam.getId(), beta.getId()));

        assertThat(beta.isOpen()).isTrue();
        assertThat(balance("sam.dev")).isEqualTo(before);
        assertMoneyAddsUp();
    }
}
