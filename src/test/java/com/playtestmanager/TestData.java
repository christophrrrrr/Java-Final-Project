package com.playtestmanager;

import com.playtestmanager.model.Booking;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.Game;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.PlaytestSession;
import com.playtestmanager.model.Report;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.Severity;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.User;
import com.playtestmanager.model.Wallet;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Ready-made entities for unit tests. Ids are normally set by the database,
 * so they are set here with ReflectionTestUtils.
 */
public final class TestData {

    public static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 10, 0);

    private TestData() {
    }

    public static User user(Long id, Role role) {
        User user = new User("user" + id, "User " + id, role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    public static Game game(Long id, User owner) {
        Game game = new Game("Lantern Keeper", "A puzzle platformer", "Puzzle", owner, NOW);
        ReflectionTestUtils.setField(game, "id", id);
        return game;
    }

    public static Build build(Long id, Game game) {
        Build build = new Build(game, "0.3.1", Platform.WINDOWS, "https://example.com/b.zip", NOW);
        ReflectionTestUtils.setField(build, "id", id);
        return build;
    }

    public static Playtest draftPlaytest(Long id, Build build) {
        Playtest playtest = new Playtest(build, "Level 2 playtest",
                LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 9));
        ReflectionTestUtils.setField(playtest, "id", id);
        return playtest;
    }

    public static Playtest openPlaytest(Long id, Build build) {
        Playtest playtest = draftPlaytest(id, build);
        playtest.addFeatureCost(FeatureType.LEVEL.getTokenCost());
        playtest.open();
        return playtest;
    }

    public static Playtest closedPlaytest(Long id, Build build) {
        Playtest playtest = openPlaytest(id, build);
        playtest.close();
        return playtest;
    }

    public static TestFeature feature(Long id, Playtest playtest, FeatureType type) {
        TestFeature feature = new TestFeature(playtest, "Feature " + id, type);
        ReflectionTestUtils.setField(feature, "id", id);
        return feature;
    }

    public static BugReport bugReport(Long id, TestFeature feature, User author, Severity severity,
                                      ReportStatus status) {
        BugReport bug = new BugReport(feature, author, "Bug " + id, severity, NOW);
        moveTo(bug, status);
        ReflectionTestUtils.setField(bug, "id", id);
        return bug;
    }

    /** Walks a NEW report through the workflow to {@code target}, the shortest allowed way. */
    public static void moveTo(Report report, ReportStatus target) {
        for (ReportStatus step : pathFromNew(target)) {
            report.changeStatus(step);
        }
    }

    private static List<ReportStatus> pathFromNew(ReportStatus target) {
        return switch (target) {
            case NEW -> List.of();
            case IN_TRIAGE -> List.of(ReportStatus.IN_TRIAGE);
            case VERIFIED, DUPLICATE, REJECTED, NEEDS_INFO -> List.of(ReportStatus.IN_TRIAGE, target);
            case FIXED -> List.of(ReportStatus.IN_TRIAGE, ReportStatus.VERIFIED, ReportStatus.FIXED);
            case CLOSED -> List.of(ReportStatus.IN_TRIAGE, ReportStatus.VERIFIED, ReportStatus.FIXED,
                    ReportStatus.CLOSED);
        };
    }

    public static Wallet wallet(User user, long balance) {
        Wallet wallet = new Wallet(user);
        if (balance > 0) {
            wallet.credit(balance);
        }
        return wallet;
    }

    public static User tester(Long id, Platform platform) {
        User user = new User("user" + id, "User " + id, Role.TESTER, platform);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    public static PlaytestSession session(Long id, Playtest playtest, LocalDateTime start, int minutes, int capacity) {
        PlaytestSession session = new PlaytestSession(playtest, start, minutes, capacity, Platform.WINDOWS);
        ReflectionTestUtils.setField(session, "id", id);
        return session;
    }

    public static Booking booking(Long id, PlaytestSession session, User tester) {
        Booking booking = new Booking(session, tester, NOW);
        ReflectionTestUtils.setField(booking, "id", id);
        return booking;
    }
}
