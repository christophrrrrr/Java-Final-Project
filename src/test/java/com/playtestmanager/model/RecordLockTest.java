package com.playtestmanager.model;

import com.playtestmanager.TestData;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RecordLockTest {

    User quinn = TestData.user(5L, Role.QA_LEAD);
    User nadia = TestData.user(9L, Role.QA_LEAD);
    BugReport bug = TestData.bugReport(50L,
            TestData.feature(40L, TestData.openPlaytest(30L, TestData.build(20L,
                    TestData.game(10L, TestData.user(1L, Role.DEVELOPER)))), FeatureType.LEVEL),
            TestData.user(3L, Role.TESTER), Severity.MAJOR, ReportStatus.NEW);

    @Test
    void newLock_lastsFifteenMinutes() {
        RecordLock lock = new RecordLock(bug, quinn, TestData.NOW);

        assertThat(lock.getExpiresAt()).isEqualTo(TestData.NOW.plusMinutes(15));
        assertThat(lock.isActiveAt(TestData.NOW.plusMinutes(14).plusSeconds(59))).isTrue();
    }

    @Test
    void lock_isGoneAtExactlyFifteenMinutes() {
        RecordLock lock = new RecordLock(bug, quinn, TestData.NOW);

        assertThat(lock.isActiveAt(TestData.NOW.plusMinutes(15))).isFalse();
    }

    @Test
    void hand_renewsForTheSameHolder() {
        RecordLock lock = new RecordLock(bug, quinn, TestData.NOW);

        lock.hand(quinn, TestData.NOW.plusMinutes(10));

        assertThat(lock.isActiveAt(TestData.NOW.plusMinutes(20))).isTrue();
        assertThat(lock.getLockedAt()).isEqualTo(TestData.NOW.plusMinutes(10));
    }

    @Test
    void hand_givesTheLockToSomeoneElse() {
        RecordLock lock = new RecordLock(bug, quinn, TestData.NOW);

        lock.hand(nadia, TestData.NOW.plusMinutes(20));

        assertThat(lock.isHeldBy(nadia)).isTrue();
        assertThat(lock.isHeldBy(quinn)).isFalse();
    }
}
