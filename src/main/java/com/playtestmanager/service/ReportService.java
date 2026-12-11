package com.playtestmanager.service;

import com.playtestmanager.dto.BugReportRequest;
import com.playtestmanager.dto.FeedbackReportRequest;
import com.playtestmanager.dto.KnownIssueResponse;
import com.playtestmanager.dto.ReportResponse;
import com.playtestmanager.exception.InvalidDuplicateException;
import com.playtestmanager.exception.InvalidReportStateException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.AuditRecordType;
import com.playtestmanager.model.BugReport;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Bug and feedback reports, and their triage.
 *
 * <p>Rules:
 * <ul>
 *   <li>only testers submit reports, and only for an OPEN playtest; a bug's feature must belong to that playtest</li>
 *   <li>status changes follow {@link ReportStatus#nextStatuses()}; anything else throws
 *       {@code InvalidStatusTransitionException} (409)</li>
 *   <li>the QA lead makes every triage step; the developer who owns the game may also mark a VERIFIED bug FIXED</li>
 *   <li>DUPLICATE is only set through {@link #markDuplicate}, which needs the original report</li>
 *   <li>the earliest report of a bug stays the original: the original must be older than the duplicate, and if
 *       the chosen original is itself a duplicate, the link goes to its original</li>
 *   <li>when a bug that already has duplicates becomes a duplicate itself, its duplicates are moved to the new
 *       original, so there are never chains of duplicates</li>
 *   <li>an original that has duplicates can still be rejected; its duplicates stay DUPLICATE and keep their link</li>
 *   <li>the severity can only be corrected before the bug is verified, so the reward amount is fixed from then on</li>
 *   <li>a tester sees their own reports and the confirmed reports of others; the game's developer, QA leads,
 *       finance and admins see all reports of a playtest</li>
 *   <li>the known-issues list of a build shows its VERIFIED bugs, title and severity only</li>
 *   <li>area E: every triage action takes or renews the QA lead's record lock ({@link RecordLockService}); while
 *       someone else holds it the change is refused with 409. The lock is dropped once the report is final.</li>
 *   <li>area E: every status and severity change is written to the audit log ({@link AuditService})</li>
 * </ul>
 */
@Service
@Transactional
public class ReportService {

    /** Statuses in which the QA lead may still correct the severity. */
    private static final Set<ReportStatus> SEVERITY_EDITABLE =
            EnumSet.of(ReportStatus.NEW, ReportStatus.IN_TRIAGE, ReportStatus.NEEDS_INFO);

    /** Roles that see every report, whatever its status. */
    private static final Set<Role> SEE_ALL_REPORTS = EnumSet.of(Role.QA_LEAD, Role.FINANCE, Role.ADMIN);

    private final ReportRepository reportRepository;
    private final BugReportRepository bugReportRepository;
    private final TestFeatureRepository featureRepository;
    private final BuildRepository buildRepository;
    private final PlaytestService playtestService;
    private final UserService userService;
    private final RecordLockService lockService;
    private final AuditService auditService;
    private final Clock clock;

    public ReportService(ReportRepository reportRepository, BugReportRepository bugReportRepository,
                         TestFeatureRepository featureRepository, BuildRepository buildRepository,
                         PlaytestService playtestService, UserService userService, RecordLockService lockService,
                         AuditService auditService, Clock clock) {
        this.reportRepository = reportRepository;
        this.bugReportRepository = bugReportRepository;
        this.featureRepository = featureRepository;
        this.buildRepository = buildRepository;
        this.playtestService = playtestService;
        this.userService = userService;
        this.lockService = lockService;
        this.auditService = auditService;
        this.clock = clock;
    }

    // --- submitting (tester) ---

    public ReportResponse submitBugReport(Long userId, Long playtestId, BugReportRequest request) {
        User tester = requireTester(userId);
        Playtest playtest = playtestService.requireOpenPlaytest(playtestId);
        TestFeature feature = featureRepository.findById(request.featureId())
                .filter(f -> f.getPlaytest().getId().equals(playtest.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Feature", request.featureId()));
        BugReport bug = new BugReport(feature, tester, request.title().strip(), request.severity(),
                request.stepsToReproduce().strip(), request.expectedResult().strip(), request.actualResult().strip(),
                now());
        return ReportResponse.from(reportRepository.save(bug));
    }

    public ReportResponse submitFeedbackReport(Long userId, Long playtestId, FeedbackReportRequest request) {
        User tester = requireTester(userId);
        Playtest playtest = playtestService.requireOpenPlaytest(playtestId);
        String comments = request.comments() == null ? "" : request.comments().strip();
        FeedbackReport feedback = new FeedbackReport(playtest, tester, request.funRating(),
                request.difficultyRating(), comments, now());
        return ReportResponse.from(reportRepository.save(feedback));
    }

    // --- reading ---

    @Transactional(readOnly = true)
    public ReportResponse getReport(Long userId, Long reportId) {
        User user = userService.requireUser(userId);
        Report report = requireReport(reportId);
        if (!canSee(user, report)) {
            throw new UnauthorizedActionException("You can only see your own reports and confirmed reports of others");
        }
        return ReportResponse.from(report);
    }

    /** The reports of a playtest that the caller may see, oldest first. */
    @Transactional(readOnly = true)
    public List<ReportResponse> listReports(Long userId, Long playtestId) {
        User user = userService.requireUser(userId);
        playtestService.requirePlaytest(playtestId);
        return reportRepository.findByPlaytestIdOrderBySubmittedAtAscIdAsc(playtestId).stream()
                .filter(report -> canSee(user, report))
                .map(ReportResponse::from)
                .toList();
    }

    /** The VERIFIED bugs of a build, most severe first. Public: only title and severity are shown. */
    @Transactional(readOnly = true)
    public List<KnownIssueResponse> listKnownIssues(Long buildId) {
        if (!buildRepository.existsById(buildId)) {
            throw new ResourceNotFoundException("Build", buildId);
        }
        return bugReportRepository.findByPlaytestBuildIdAndStatus(buildId, ReportStatus.VERIFIED).stream()
                .sorted(Comparator.comparing(BugReport::getSeverity).thenComparing(BugReport::getId))
                .map(KnownIssueResponse::from)
                .toList();
    }

    // --- triage ---

    /** Moves a report one step in the workflow. DUPLICATE needs an original, so it goes through markDuplicate. */
    public ReportResponse changeStatus(Long userId, Long reportId, ReportStatus next) {
        User user = userService.requireUser(userId);
        Report report = requireReport(reportId);
        if (next == ReportStatus.DUPLICATE) {
            throw new InvalidReportStateException(
                    "Use POST /api/bug-reports/" + reportId + "/duplicate with the original report to mark a duplicate");
        }
        requireMayMove(user, report, next);
        holdLock(user, report);
        ReportStatus before = report.getStatus();
        report.changeStatus(next);
        auditService.record(user, AuditRecordType.REPORT, reportId, "status", before, next);
        releaseIfFinal(report);
        return ReportResponse.from(report);
    }

    /**
     * Marks a bug as a duplicate of an earlier one. If {@code originalId} is itself a duplicate, the link goes to
     * its original, so every duplicate points straight at the earliest report. Reports that were duplicates of
     * {@code bugReportId} are moved to the same original, so no chain is left behind.
     */
    public ReportResponse markDuplicate(Long userId, Long bugReportId, Long originalId) {
        User qaLead = userService.requireUser(userId);
        requireQaLead(qaLead);
        BugReport bug = requireBugReport(bugReportId);
        BugReport original = requireBugReport(originalId);
        while (original.getStatus() == ReportStatus.DUPLICATE && original.getDuplicateOf() != null) {
            original = original.getDuplicateOf();
        }
        if (original.getId().equals(bug.getId())) {
            throw new InvalidDuplicateException("Bug report " + bugReportId + " cannot be a duplicate of itself");
        }
        if (!original.getPlaytest().getId().equals(bug.getPlaytest().getId())) {
            throw new InvalidDuplicateException("Bug report " + original.getId()
                    + " belongs to another playtest, a duplicate must be from the same one");
        }
        if (original.getStatus() == ReportStatus.REJECTED) {
            throw new InvalidDuplicateException("Bug report " + original.getId()
                    + " was rejected, it cannot be the original");
        }
        if (!original.isEarlierThan(bug)) {
            throw new InvalidDuplicateException("Bug report " + bug.getId() + " was submitted before "
                    + original.getId() + ", so " + bug.getId() + " stays the original. Mark " + original.getId()
                    + " as a duplicate of " + bug.getId() + " instead");
        }
        lockService.claim(qaLead, bug);
        ReportStatus before = bug.getStatus();
        bug.markDuplicateOf(original);
        auditService.record(qaLead, AuditRecordType.REPORT, bugReportId, "status", before,
                bug.getStatus() + " of report " + original.getId());
        repointDuplicates(qaLead, bug, original);
        releaseIfFinal(bug);
        return ReportResponse.from(bug);
    }

    /** The QA lead corrects a bug's severity, only until it is verified. */
    public ReportResponse changeSeverity(Long userId, Long bugReportId, Severity severity) {
        User qaLead = userService.requireUser(userId);
        requireQaLead(qaLead);
        BugReport bug = requireBugReport(bugReportId);
        if (!SEVERITY_EDITABLE.contains(bug.getStatus())) {
            throw new InvalidReportStateException("Bug report " + bugReportId + " is " + bug.getStatus()
                    + ", the severity can only be changed before it is verified");
        }
        lockService.claim(qaLead, bug);
        Severity before = bug.getSeverity();
        bug.changeSeverity(severity);
        auditService.record(qaLead, AuditRecordType.REPORT, bugReportId, "severity", before, severity);
        return ReportResponse.from(bug);
    }

    // --- helpers ---

    /**
     * Moves every duplicate of {@code oldOriginal} to {@code newOriginal}. Those duplicates are final, so their
     * locks were already released and none is taken here; each move is still written to the audit log.
     */
    private void repointDuplicates(User qaLead, BugReport oldOriginal, BugReport newOriginal) {
        for (BugReport duplicate : bugReportRepository.findByDuplicateOfIdOrderByIdAsc(oldOriginal.getId())) {
            duplicate.repointDuplicateTo(newOriginal);
            auditService.record(qaLead, AuditRecordType.REPORT, duplicate.getId(), "duplicateOf",
                    oldOriginal.getId(), newOriginal.getId());
        }
    }

    /**
     * A QA lead takes or renews the lock. The developer marking FIXED is not triaging, so they don't take it,
     * but they are still refused while a QA lead holds it.
     */
    private void holdLock(User user, Report report) {
        if (user.hasRole(Role.QA_LEAD)) {
            lockService.claim(user, report);
        } else {
            lockService.requireNotLockedByOther(user, report);
        }
    }

    /** Nobody triages a final report any more, so its lock would only block others until it expires. */
    private void releaseIfFinal(Report report) {
        if (report.getStatus().isFinal()) {
            lockService.release(report);
        }
    }

    /** QA leads make every step; the game's developer may only mark a verified bug as fixed. */
    private void requireMayMove(User user, Report report, ReportStatus next) {
        if (user.hasRole(Role.QA_LEAD)) {
            return;
        }
        boolean developerMarksFixed = next == ReportStatus.FIXED && ownsGame(user, report);
        if (!developerMarksFixed) {
            throw new UnauthorizedActionException(ownsGame(user, report)
                    ? "The game's developer can only mark a verified bug as FIXED, the rest is up to the QA lead"
                    : "Only a QA lead can triage reports");
        }
    }

    private boolean canSee(User user, Report report) {
        if (SEE_ALL_REPORTS.contains(user.getRole()) || ownsGame(user, report)) {
            return true;
        }
        if (report.getAuthor().getId().equals(user.getId())) {
            return true;
        }
        return report instanceof BugReport bug && bug.isConfirmed();
    }

    private static boolean ownsGame(User user, Report report) {
        return report.getPlaytest().getBuild().getGame().isOwnedBy(user);
    }

    private User requireTester(Long userId) {
        User user = userService.requireUser(userId);
        if (!user.hasRole(Role.TESTER)) {
            throw new UnauthorizedActionException("Only testers can submit reports");
        }
        return user;
    }

    private static void requireQaLead(User user) {
        if (!user.hasRole(Role.QA_LEAD)) {
            throw new UnauthorizedActionException("Only a QA lead can triage reports");
        }
    }

    private Report requireReport(Long reportId) {
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report", reportId));
    }

    private BugReport requireBugReport(Long bugReportId) {
        return bugReportRepository.findById(bugReportId)
                .orElseThrow(() -> new ResourceNotFoundException("Bug report", bugReportId));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
