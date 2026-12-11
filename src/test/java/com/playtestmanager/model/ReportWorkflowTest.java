package com.playtestmanager.model;

import com.playtestmanager.TestData;
import com.playtestmanager.exception.InvalidStatusTransitionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Every allowed and every forbidden status change, plus the bug and feedback entity rules. */
class ReportWorkflowTest {

    User developer = TestData.user(1L, Role.DEVELOPER);
    User tester = TestData.user(3L, Role.TESTER);
    Playtest playtest = TestData.openPlaytest(30L, TestData.build(20L, TestData.game(10L, developer)));
    TestFeature feature = TestData.feature(40L, playtest, FeatureType.LEVEL);

    /** The 8 changes the workflow allows. */
    private static final Set<String> ALLOWED = Set.of(
            "NEW>IN_TRIAGE",
            "IN_TRIAGE>VERIFIED", "IN_TRIAGE>DUPLICATE", "IN_TRIAGE>REJECTED", "IN_TRIAGE>NEEDS_INFO",
            "NEEDS_INFO>IN_TRIAGE",
            "VERIFIED>FIXED",
            "FIXED>CLOSED");

    private BugReport bugIn(ReportStatus status) {
        return TestData.bugReport(50L, feature, tester, Severity.MAJOR, status);
    }

    static Stream<Arguments> allowedChanges() {
        return allPairs().filter(a -> ALLOWED.contains(a.get()[0] + ">" + a.get()[1]));
    }

    static Stream<Arguments> forbiddenChanges() {
        return allPairs().filter(a -> !ALLOWED.contains(a.get()[0] + ">" + a.get()[1]));
    }

    private static Stream<Arguments> allPairs() {
        return EnumSet.allOf(ReportStatus.class).stream()
                .flatMap(from -> EnumSet.allOf(ReportStatus.class).stream().map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} -> {1} is allowed")
    @MethodSource("allowedChanges")
    void changeStatus_allowedChangeIsApplied(ReportStatus from, ReportStatus to) {
        // Arrange
        BugReport bug = bugIn(from);

        // Act
        bug.changeStatus(to);

        // Assert
        assertThat(bug.getStatus()).isEqualTo(to);
    }

    @ParameterizedTest(name = "{0} -> {1} is forbidden")
    @MethodSource("forbiddenChanges")
    void changeStatus_forbiddenChangeThrowsAndKeepsStatus(ReportStatus from, ReportStatus to) {
        BugReport bug = bugIn(from);

        assertThrows(InvalidStatusTransitionException.class, () -> bug.changeStatus(to));
        assertThat(bug.getStatus()).isEqualTo(from);
    }

    @Test
    void workflow_hasExactlyEightAllowedChanges() {
        long allowed = EnumSet.allOf(ReportStatus.class).stream().mapToLong(s -> s.nextStatuses().size()).sum();

        assertThat(allowed).isEqualTo(ALLOWED.size());
    }

    @ParameterizedTest
    @CsvSource({"DUPLICATE", "REJECTED", "CLOSED"})
    void finalStatuses_leadNowhere(ReportStatus status) {
        assertThat(status.isFinal()).isTrue();
    }

    @Test
    void newReport_startsAsNew() {
        assertThat(new BugReport(feature, tester, "Crash", Severity.CRITICAL, TestData.NOW).getStatus())
                .isEqualTo(ReportStatus.NEW);
    }

    @ParameterizedTest
    @CsvSource({"VERIFIED,true", "FIXED,true", "CLOSED,true", "NEW,false", "IN_TRIAGE,false", "DUPLICATE,false",
            "REJECTED,false", "NEEDS_INFO,false"})
    void isConfirmed_onlyForVerifiedAndLater(ReportStatus status, boolean confirmed) {
        assertThat(bugIn(status).isConfirmed()).isEqualTo(confirmed);
    }

    // --- duplicates ---

    @Test
    void markDuplicateOf_linksTheOriginalAndSetsDuplicate() {
        BugReport original = TestData.bugReport(50L, feature, tester, Severity.MAJOR, ReportStatus.VERIFIED);
        BugReport copy = TestData.bugReport(51L, feature, tester, Severity.MAJOR, ReportStatus.IN_TRIAGE);

        copy.markDuplicateOf(original);

        assertThat(copy.getStatus()).isEqualTo(ReportStatus.DUPLICATE);
        assertThat(copy.getDuplicateOf()).isSameAs(original);
    }

    @Test
    void repointDuplicateTo_movesTheLinkAndKeepsDuplicate() {
        BugReport first = TestData.bugReport(50L, feature, tester, Severity.MAJOR, ReportStatus.VERIFIED);
        BugReport second = TestData.bugReport(51L, feature, tester, Severity.MAJOR, ReportStatus.IN_TRIAGE);
        BugReport third = TestData.bugReport(52L, feature, tester, Severity.MAJOR, ReportStatus.IN_TRIAGE);
        third.markDuplicateOf(second);

        third.repointDuplicateTo(first);

        assertThat(third.getDuplicateOf()).isSameAs(first);
        assertThat(third.getStatus()).isEqualTo(ReportStatus.DUPLICATE);
    }

    @Test
    void repointDuplicateTo_onlyForDuplicates() {
        BugReport first = TestData.bugReport(50L, feature, tester, Severity.MAJOR, ReportStatus.VERIFIED);
        BugReport open = TestData.bugReport(51L, feature, tester, Severity.MAJOR, ReportStatus.IN_TRIAGE);

        assertThrows(IllegalStateException.class, () -> open.repointDuplicateTo(first));
        assertThat(open.getDuplicateOf()).isNull();
    }

    @Test
    void markDuplicateOf_newReportMustBeTriagedFirst() {
        BugReport original = TestData.bugReport(50L, feature, tester, Severity.MAJOR, ReportStatus.VERIFIED);
        BugReport copy = TestData.bugReport(51L, feature, tester, Severity.MAJOR, ReportStatus.NEW);

        assertThrows(InvalidStatusTransitionException.class, () -> copy.markDuplicateOf(original));
        assertThat(copy.getDuplicateOf()).isNull();
    }

    @Test
    void isEarlierThan_comparesTimeThenId() {
        BugReport first = new BugReport(feature, tester, "A", Severity.MINOR, TestData.NOW);
        BugReport later = new BugReport(feature, tester, "B", Severity.MINOR, TestData.NOW.plusMinutes(1));
        BugReport sameTimeHigherId = TestData.bugReport(9L, feature, tester, Severity.MINOR, ReportStatus.NEW);
        BugReport sameTimeLowerId = TestData.bugReport(8L, feature, tester, Severity.MINOR, ReportStatus.NEW);

        assertThat(first.isEarlierThan(later)).isTrue();
        assertThat(later.isEarlierThan(first)).isFalse();
        assertThat(sameTimeLowerId.isEarlierThan(sameTimeHigherId)).isTrue();
        assertThat(sameTimeHigherId.isEarlierThan(sameTimeLowerId)).isFalse();
    }

    // --- feedback ---

    @Test
    void feedback_keepsRatingsAndUsesTheSameWorkflow() {
        FeedbackReport feedback = new FeedbackReport(playtest, tester, 5, 2, "Great", LocalDateTime.of(2026, 11, 25, 9, 0));

        feedback.changeStatus(ReportStatus.IN_TRIAGE);

        assertThat(feedback.getFunRating()).isEqualTo(5);
        assertThat(feedback.getDifficultyRating()).isEqualTo(2);
        assertThat(feedback.getType()).isEqualTo("FEEDBACK");
        assertThrows(InvalidStatusTransitionException.class, () -> feedback.changeStatus(ReportStatus.CLOSED));
    }

    @ParameterizedTest
    @CsvSource({"0,3", "6,3", "3,0", "3,6"})
    void feedback_rejectsRatingOutsideOneToFive(int fun, int difficulty) {
        assertThrows(IllegalArgumentException.class,
                () -> new FeedbackReport(playtest, tester, fun, difficulty, "", TestData.NOW));
    }
}
