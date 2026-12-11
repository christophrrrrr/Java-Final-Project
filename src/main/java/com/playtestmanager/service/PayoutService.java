package com.playtestmanager.service;

import com.playtestmanager.dto.PayoutResponse;
import com.playtestmanager.dto.RewardRequest;
import com.playtestmanager.dto.RewardRuleRequest;
import com.playtestmanager.dto.RewardRuleResponse;
import com.playtestmanager.dto.TokenOverviewResponse;
import com.playtestmanager.dto.TokenOverviewResponse.FeatureTokens;
import com.playtestmanager.exception.FeatureBudgetExceededException;
import com.playtestmanager.exception.InvalidPayoutStateException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.exception.InvalidRewardRuleException;
import com.playtestmanager.exception.ReportNotEligibleException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.Payout;
import com.playtestmanager.model.PayoutStatus;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.RewardRuleType;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BugReportRepository;
import com.playtestmanager.repository.PayoutRepository;
import com.playtestmanager.repository.TestFeatureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Reward rules and payouts.
 *
 * <p>Rules:
 * <ul>
 *   <li>only the developer who owns the game chooses the reward rule, and only while the playtest is a draft</li>
 *   <li>reward amounts must be greater than 0</li>
 *   <li>only verified bug reports (and later FIXED or CLOSED) earn a reward; duplicates and rejected reports earn nothing</li>
 *   <li>a bug report gets at most one payout, so it is never paid twice</li>
 *   <li>payouts are only created while the playtest is open, and the payouts still waiting for a feature can
 *       never add up to more than its pot has left, so every payout that is created can also be paid</li>
 *   <li>only finance creates, approves and pays payouts: PENDING -> APPROVED -> PAID</li>
 *   <li>paying goes through TokenLedgerService.payReward, so a payout never takes more than the feature has left</li>
 * </ul>
 */
@Service
@Transactional
public class PayoutService {

    private final PayoutRepository payoutRepository;
    private final BugReportRepository bugReportRepository;
    private final TestFeatureRepository featureRepository;
    private final PlaytestService playtestService;
    private final UserService userService;
    private final TokenLedgerService tokenLedgerService;
    private final AuditService auditService;
    private final Clock clock;

    public PayoutService(PayoutRepository payoutRepository, BugReportRepository bugReportRepository,
                         TestFeatureRepository featureRepository, PlaytestService playtestService,
                         UserService userService, TokenLedgerService tokenLedgerService, AuditService auditService,
                         Clock clock) {
        this.payoutRepository = payoutRepository;
        this.bugReportRepository = bugReportRepository;
        this.featureRepository = featureRepository;
        this.playtestService = playtestService;
        this.userService = userService;
        this.tokenLedgerService = tokenLedgerService;
        this.auditService = auditService;
        this.clock = clock;
    }

    // --- reward rule ---

    @Transactional(readOnly = true)
    public RewardRuleResponse getRewardRule(Long playtestId) {
        return RewardRuleResponse.from(playtestService.requirePlaytest(playtestId));
    }

    public RewardRuleResponse setRewardRule(Long userId, Long playtestId, RewardRuleRequest request) {
        User user = userService.requireUser(userId);
        Playtest playtest = playtestService.requirePlaytest(playtestId);
        if (!playtest.getBuild().getGame().isOwnedBy(user)) {
            throw new UnauthorizedActionException("Only the developer who owns this game can change its reward rule");
        }
        if (!playtest.isDraft()) {
            throw new InvalidPlaytestStateException("The reward rule can only be changed while the playtest is a draft");
        }
        String before = describeRule(playtest);
        if (request.type() == RewardRuleType.FLAT) {
            playtest.useFlatReward(required(request.flatReward(), "flatReward"));
        } else {
            playtest.useSeverityBounty(required(request.criticalReward(), "criticalReward"),
                    required(request.majorReward(), "majorReward"),
                    required(request.minorReward(), "minorReward"));
        }
        auditService.record(user, AuditRecordType.PLAYTEST, playtestId, "rewardRule", before, describeRule(playtest));
        return RewardRuleResponse.from(playtest);
    }

    /** For the audit log, e.g. "SEVERITY_BOUNTY 200/80/20" or "FLAT 50". */
    private static String describeRule(Playtest playtest) {
        RewardRuleResponse rule = RewardRuleResponse.from(playtest);
        if (rule.type() == RewardRuleType.FLAT) {
            return "FLAT " + rule.criticalReward();
        }
        return rule.type() + " " + rule.criticalReward() + "/" + rule.majorReward() + "/" + rule.minorReward();
    }

    private static long required(Long amount, String name) {
        if (amount == null) {
            throw new InvalidRewardRuleException(name + " is required for this rule");
        }
        return amount;
    }

    // --- payouts ---

    /** Creates a PENDING payout for a confirmed bug. The amount comes from the playtest's reward rule. */
    public PayoutResponse createPayout(Long userId, Long bugReportId) {
        requireFinance(userId);
        // Before the report is loaded: waits for a closePlaytest or createPayout that is busy with this playtest
        playtestService.lockPlaytestOfReport(bugReportId);
        BugReport bug = bugReportRepository.findById(bugReportId)
                .orElseThrow(() -> new ResourceNotFoundException("Bug report", bugReportId));
        if (!bug.isConfirmed()) {
            throw new ReportNotEligibleException("Bug report " + bugReportId + " is " + bug.getStatus()
                    + ", only verified, fixed or closed bugs earn a reward");
        }
        if (payoutRepository.existsByBugReportId(bugReportId)) {
            throw new ReportNotEligibleException("Bug report " + bugReportId + " already has a payout");
        }
        Playtest playtest = bug.getPlaytest();
        if (!playtest.isOpen()) {
            throw new InvalidPlaytestStateException("Playtest " + playtest.getId() + " is " + playtest.getStatus()
                    + ", payouts can only be created while it is open");
        }
        long tokens = playtest.getRewardRule().rewardFor(bug.getSeverity());
        TestFeature feature = bug.getFeature();
        long available = feature.getTokensLeft() - tokensWaiting(feature);
        if (tokens > available) {
            throw new FeatureBudgetExceededException(feature.getName(), tokens, available);
        }
        Payout payout = new Payout(bug, tokens, now());
        return PayoutResponse.from(payoutRepository.save(payout));
    }

    public PayoutResponse approvePayout(Long userId, Long payoutId) {
        User finance = requireFinance(userId);
        Payout payout = requirePayout(payoutId);
        if (payout.getStatus() != PayoutStatus.PENDING) {
            throw new InvalidPayoutStateException("Payout " + payoutId + " is " + payout.getStatus()
                    + ", only a pending payout can be approved");
        }
        payout.approve();
        auditService.record(finance, AuditRecordType.PAYOUT, payoutId, "status", PayoutStatus.PENDING,
                payout.getStatus());
        return PayoutResponse.from(payout);
    }

    /** Moves the tokens. If the feature's pot is too small, the ledger throws and nothing changes. */
    public PayoutResponse payPayout(Long userId, Long payoutId) {
        User finance = requireFinance(userId);
        Payout payout = requirePayout(payoutId);
        if (payout.getStatus() != PayoutStatus.APPROVED) {
            throw new InvalidPayoutStateException("Payout " + payoutId + " is " + payout.getStatus()
                    + ", only an approved payout can be paid");
        }
        String note = "Payout " + payoutId + " for bug report " + payout.getBugReport().getId();
        tokenLedgerService.payReward(userId, payout.getFeature().getId(),
                new RewardRequest(payout.getTester().getId(), payout.getTokens(), note));
        payout.markPaid(now());
        auditService.record(finance, AuditRecordType.PAYOUT, payoutId, "status", PayoutStatus.APPROVED,
                payout.getStatus());
        return PayoutResponse.from(payout);
    }

    @Transactional(readOnly = true)
    public List<PayoutResponse> listPayouts(Long playtestId) {
        playtestService.requirePlaytest(playtestId);
        return payoutRepository.findByFeaturePlaytestIdOrderByIdAsc(playtestId).stream()
                .map(PayoutResponse::from)
                .toList();
    }

    // --- token overview ---

    @Transactional(readOnly = true)
    public TokenOverviewResponse getTokenOverview(Long playtestId) {
        Playtest playtest = playtestService.requirePlaytest(playtestId);
        List<Payout> payouts = payoutRepository.findByFeaturePlaytestIdOrderByIdAsc(playtestId);

        List<FeatureTokens> features = new ArrayList<>();
        long paid = 0;
        long pending = 0;
        long refunded = 0;
        long left = 0;
        for (TestFeature feature : featureRepository.findByPlaytestIdOrderByIdAsc(playtestId)) {
            long featurePending = 0;
            for (Payout payout : payouts) {
                if (payout.isWaiting() && payout.getFeature().getId().equals(feature.getId())) {
                    featurePending += payout.getTokens();
                }
            }
            features.add(new FeatureTokens(feature.getId(), feature.getName(), feature.getTokenCost(),
                    feature.getTokensPaid(), featurePending, feature.getTokensLeft()));
            paid += feature.getTokensPaid();
            pending += featurePending;
            refunded += feature.getTokensRefunded();
            left += feature.getTokensLeft();
        }
        long funded = playtest.isDraft() ? 0 : playtest.getTokenCost();
        return new TokenOverviewResponse(playtest.getId(), playtest.getStatus(), funded, paid, pending, refunded,
                left, features);
    }

    /** Tokens of the feature's payouts that are PENDING or APPROVED: promised, but still in the pot. */
    private long tokensWaiting(TestFeature feature) {
        return payoutRepository.findByFeatureIdAndStatusNot(feature.getId(), PayoutStatus.PAID).stream()
                .mapToLong(Payout::getTokens)
                .sum();
    }

    private User requireFinance(Long userId) {
        User user = userService.requireUser(userId);
        if (!user.hasRole(Role.FINANCE)) {
            throw new UnauthorizedActionException("Only finance can handle payouts");
        }
        return user;
    }

    private Payout requirePayout(Long payoutId) {
        return payoutRepository.findById(payoutId)
                .orElseThrow(() -> new ResourceNotFoundException("Payout", payoutId));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
