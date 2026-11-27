package com.playtestmanager.service;

import com.playtestmanager.dto.RewardRequest;
import com.playtestmanager.dto.TransactionResponse;
import com.playtestmanager.dto.WalletResponse;
import com.playtestmanager.exception.FeatureBudgetExceededException;
import com.playtestmanager.exception.InsufficientTokensException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.exception.InvalidRewardException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.TokenTransaction;
import com.playtestmanager.model.User;
import com.playtestmanager.model.Wallet;
import com.playtestmanager.repository.TestFeatureRepository;
import com.playtestmanager.repository.TokenTransactionRepository;
import com.playtestmanager.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * The token flow. Every time tokens move, this service changes the wallet(s) and the feature pot
 * and writes one {@link TokenTransaction}, all in one database transaction: either everything is saved or nothing.
 *
 * <p>Rules:
 * <ul>
 *   <li>only developers buy tokens, only testers cash them out, only finance pays rewards</li>
 *   <li>a wallet never goes below 0</li>
 *   <li>a reward is paid from the pot of the feature the bug was found in, and never more than what is left</li>
 *   <li>rewards are only paid while the playtest is open; when it closes, what is left goes back to the developer</li>
 * </ul>
 * Because of this, a wallet's balance always equals the tokens it received minus the tokens it sent.
 */
@Service
@Transactional
public class TokenLedgerService {

    /** Simulated exchange rate: 1 token = 10 cents. No real money is involved. */
    public static final BigDecimal EURO_PER_TOKEN = new BigDecimal("0.10");

    private final WalletRepository walletRepository;
    private final TokenTransactionRepository transactionRepository;
    private final TestFeatureRepository featureRepository;
    private final UserService userService;
    private final Clock clock;

    public TokenLedgerService(WalletRepository walletRepository, TokenTransactionRepository transactionRepository,
                              TestFeatureRepository featureRepository, UserService userService, Clock clock) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.featureRepository = featureRepository;
        this.userService = userService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(Long userId) {
        User user = userService.requireUser(userId);
        long balance = walletRepository.findByUserId(user.getId()).map(Wallet::getBalance).orElse(0L);
        return new WalletResponse(user.getId(), balance, toEuros(balance));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getHistory(Long userId) {
        User user = userService.requireUser(userId);
        return transactionRepository.findHistory(user.getId()).stream()
                .map(TransactionResponse::from)
                .toList();
    }

    public TransactionResponse buyTokens(Long userId, long tokens) {
        User developer = userService.requireUser(userId);
        if (!developer.hasRole(Role.DEVELOPER)) {
            throw new UnauthorizedActionException("Only developers can buy tokens");
        }
        walletOf(developer).credit(tokens);
        return record(TokenTransaction.purchase(developer, tokens, toEuros(tokens), now()));
    }

    public TransactionResponse cashOut(Long userId, long tokens) {
        User tester = userService.requireUser(userId);
        if (!tester.hasRole(Role.TESTER)) {
            throw new UnauthorizedActionException("Only testers can cash out tokens");
        }
        Wallet wallet = walletOf(tester);
        requireFunds(wallet, tokens);
        wallet.debit(tokens);
        return record(TokenTransaction.cashOut(tester, tokens, toEuros(tokens), now()));
    }

    /** Called by PlaytestService when a playtest opens: the developer pays for all its features at once. */
    public void fundPlaytest(User developer, Playtest playtest) {
        long cost = playtest.getTokenCost();
        Wallet wallet = walletOf(developer);
        requireFunds(wallet, cost);
        wallet.debit(cost);
        transactionRepository.save(TokenTransaction.fundPlaytest(developer, playtest, cost, now()));
    }

    /**
     * Finance pays a tester for a confirmed bug, out of the pot of the feature the bug is in.
     * Until area D adds payouts, finance calls this directly with the amount.
     */
    public TransactionResponse payReward(Long userId, Long featureId, RewardRequest request) {
        User payer = userService.requireUser(userId);
        if (!payer.hasRole(Role.FINANCE)) {
            throw new UnauthorizedActionException("Only finance can pay rewards");
        }
        TestFeature feature = featureRepository.findById(featureId)
                .orElseThrow(() -> new ResourceNotFoundException("Feature", featureId));
        if (!feature.getPlaytest().isOpen()) {
            throw new InvalidPlaytestStateException("Rewards can only be paid while the playtest is open");
        }
        User tester = userService.requireUser(request.testerId());
        if (!tester.hasRole(Role.TESTER)) {
            throw new InvalidRewardException("Rewards can only be paid to testers");
        }
        long tokens = request.tokens();
        if (tokens > feature.getTokensLeft()) {
            throw new FeatureBudgetExceededException(feature.getName(), tokens, feature.getTokensLeft());
        }
        feature.payOut(tokens);
        walletOf(tester).credit(tokens);
        return record(TokenTransaction.reward(feature, tester, tokens, request.note(), now()));
    }

    /**
     * Called by PlaytestService when an open playtest closes: every feature's leftover tokens go back to the
     * developer in one REFUND transaction. Returns how many tokens were refunded.
     */
    public long refundPlaytest(Playtest playtest) {
        long total = 0;
        for (TestFeature feature : featureRepository.findByPlaytestIdOrderByIdAsc(playtest.getId())) {
            total += feature.refundRemaining();
        }
        if (total > 0) {
            User developer = playtest.getBuild().getGame().getOwner();
            walletOf(developer).credit(total);
            transactionRepository.save(TokenTransaction.refund(developer, playtest, total, now()));
        }
        return total;
    }

    /** The user's wallet; created empty the first time tokens move to or from it. */
    private Wallet walletOf(User user) {
        return walletRepository.findByUserId(user.getId())
                .orElseGet(() -> walletRepository.save(new Wallet(user)));
    }

    private static void requireFunds(Wallet wallet, long tokens) {
        if (!wallet.canAfford(tokens)) {
            throw new InsufficientTokensException(tokens, wallet.getBalance());
        }
    }

    private TransactionResponse record(TokenTransaction transaction) {
        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    static BigDecimal toEuros(long tokens) {
        return EURO_PER_TOKEN.multiply(BigDecimal.valueOf(tokens)).setScale(2, RoundingMode.UNNECESSARY);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
