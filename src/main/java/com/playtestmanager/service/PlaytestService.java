package com.playtestmanager.service;

import com.playtestmanager.dto.FeatureRequest;
import com.playtestmanager.dto.FeatureResponse;
import com.playtestmanager.dto.PlaytestRequest;
import com.playtestmanager.dto.PlaytestResponse;
import com.playtestmanager.exception.InvalidDateRangeException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.exception.PlaytestClosedException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.PayoutStatus;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.PayoutRepository;
import com.playtestmanager.repository.PlaytestRepository;
import com.playtestmanager.repository.TestFeatureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Playtests: a test round for one build, with the features to test.
 *
 * <p>Lifecycle: DRAFT -> OPEN -> CLOSED.
 * <ul>
 *   <li>only the developer who owns the game can create, change, open or close its playtests</li>
 *   <li>the end date cannot be before the start date (a one-day playtest is fine)</li>
 *   <li>features can only be added while the playtest is a draft; each costs what its type costs</li>
 *   <li>opening needs at least one feature and takes the total cost from the developer's wallet</li>
 *   <li>closing an open playtest gives the tokens that were not paid out back to the developer</li>
 *   <li>an open playtest cannot be closed while payouts are still waiting for finance, because after the refund
 *       there would be nothing left to pay them from</li>
 *   <li>a closed playtest cannot be closed again or used by other areas</li>
 * </ul>
 */
@Service
@Transactional
public class PlaytestService {

    private final PlaytestRepository playtestRepository;
    private final BuildRepository buildRepository;
    private final TestFeatureRepository featureRepository;
    private final UserService userService;
    private final PayoutRepository payoutRepository;
    private final TokenLedgerService tokenLedgerService;
    private final AuditService auditService;

    public PlaytestService(PlaytestRepository playtestRepository, BuildRepository buildRepository,
                           TestFeatureRepository featureRepository, PayoutRepository payoutRepository,
                           UserService userService, TokenLedgerService tokenLedgerService,
                           AuditService auditService) {
        this.playtestRepository = playtestRepository;
        this.buildRepository = buildRepository;
        this.featureRepository = featureRepository;
        this.payoutRepository = payoutRepository;
        this.userService = userService;
        this.tokenLedgerService = tokenLedgerService;
        this.auditService = auditService;
    }

    public PlaytestResponse createPlaytest(Long userId, Long buildId, PlaytestRequest request) {
        User user = userService.requireUser(userId);
        Build build = buildRepository.findById(buildId)
                .orElseThrow(() -> new ResourceNotFoundException("Build", buildId));
        if (!build.getGame().isOwnedBy(user)) {
            throw new UnauthorizedActionException("Only the developer who owns this game can create playtests");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw new InvalidDateRangeException("End date cannot be before start date");
        }
        Playtest playtest = new Playtest(build, request.title(), request.startDate(), request.endDate());
        return PlaytestResponse.from(playtestRepository.save(playtest));
    }

    @Transactional(readOnly = true)
    public PlaytestResponse getPlaytest(Long playtestId) {
        return PlaytestResponse.from(requirePlaytest(playtestId));
    }

    @Transactional(readOnly = true)
    public List<PlaytestResponse> listPlaytests(Long buildId) {
        if (!buildRepository.existsById(buildId)) {
            throw new ResourceNotFoundException("Build", buildId);
        }
        return playtestRepository.findByBuildIdOrderByStartDateDesc(buildId).stream()
                .map(PlaytestResponse::from)
                .toList();
    }

    public FeatureResponse addFeature(Long userId, Long playtestId, FeatureRequest request) {
        User user = userService.requireUser(userId);
        Playtest playtest = requirePlaytest(playtestId);
        requireOwner(playtest, user, "add features to");
        if (!playtest.isDraft()) {
            throw new InvalidPlaytestStateException("Features can only be added while the playtest is a draft");
        }
        TestFeature feature = new TestFeature(playtest, request.name(), request.type());
        long budgetBefore = playtest.getTokenCost();
        playtest.addFeatureCost(feature.getTokenCost());
        auditService.record(user, AuditRecordType.PLAYTEST, playtestId, "budget", budgetBefore,
                playtest.getTokenCost());
        return FeatureResponse.from(featureRepository.save(feature));
    }

    @Transactional(readOnly = true)
    public List<FeatureResponse> listFeatures(Long playtestId) {
        requirePlaytest(playtestId);
        return featureRepository.findByPlaytestIdOrderByIdAsc(playtestId).stream()
                .map(FeatureResponse::from)
                .toList();
    }

    /** DRAFT -> OPEN. If the developer cannot pay, the exception rolls everything back and it stays a draft. */
    public PlaytestResponse openPlaytest(Long userId, Long playtestId) {
        User user = userService.requireUser(userId);
        Playtest playtest = requirePlaytest(playtestId);
        requireOwner(playtest, user, "open");
        if (!playtest.isDraft()) {
            throw new InvalidPlaytestStateException("Only a draft playtest can be opened");
        }
        if (playtest.getTokenCost() == 0) {
            throw new InvalidPlaytestStateException("Add at least one feature before opening the playtest");
        }
        tokenLedgerService.fundPlaytest(user, playtest);
        playtest.open();
        return PlaytestResponse.from(playtest);
    }

    /** DRAFT or OPEN -> CLOSED. An open playtest refunds what was not paid out; a draft has nothing to refund. */
    public PlaytestResponse closePlaytest(Long userId, Long playtestId) {
        User user = userService.requireUser(userId);
        Playtest playtest = playtestRepository.findByIdForUpdate(playtestId)
                .orElseThrow(() -> new ResourceNotFoundException("Playtest", playtestId));
        if (playtest.isClosed()) {
            throw new PlaytestClosedException(playtestId);
        }
        requireOwner(playtest, user, "close");
        if (playtest.isOpen()) {
            long waiting = payoutRepository.countByFeaturePlaytestIdAndStatusNot(playtestId, PayoutStatus.PAID);
            if (waiting > 0) {
                throw new InvalidPlaytestStateException("Playtest " + playtestId + " still has " + waiting
                        + " payout(s) waiting for finance. They must be paid before the playtest can be closed");
            }
            tokenLedgerService.refundPlaytest(playtest);
        }
        playtest.close();
        return PlaytestResponse.from(playtest);
    }

    /**
     * For PayoutService: locks the playtest of a report until the transaction ends, the same lock that
     * closePlaytest takes. Call it before the report is loaded, so the playtest is read after the lock.
     */
    public void lockPlaytestOfReport(Long reportId) {
        playtestRepository.findByReportIdForUpdate(reportId);
    }

    /** For other areas: the playtest, or ResourceNotFoundException. */
    @Transactional(readOnly = true)
    public Playtest requirePlaytest(Long playtestId) {
        return playtestRepository.findById(playtestId)
                .orElseThrow(() -> new ResourceNotFoundException("Playtest", playtestId));
    }

    /** For other areas (sessions, reports): the playtest, but only while it is open (paid for and not closed). */
    @Transactional(readOnly = true)
    public Playtest requireOpenPlaytest(Long playtestId) {
        Playtest playtest = requirePlaytest(playtestId);
        if (playtest.isClosed()) {
            throw new PlaytestClosedException(playtestId);
        }
        if (playtest.isDraft()) {
            throw new InvalidPlaytestStateException("Playtest " + playtestId + " is not open yet");
        }
        return playtest;
    }

    private static void requireOwner(Playtest playtest, User user, String action) {
        if (!playtest.getBuild().getGame().isOwnedBy(user)) {
            throw new UnauthorizedActionException(
                    "Only the developer who owns this game can " + action + " its playtests");
        }
    }
}
