package com.playtestmanager;

import com.playtestmanager.exception.RecordLockedException;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.repository.BugReportRepository;
import com.playtestmanager.repository.UserRepository;
import com.playtestmanager.service.RecordLockService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two QA leads try to lock the same report at the same moment, each in their own transaction (no
 * {@code @Transactional} on this class, so each call commits). Exactly one may get it.
 */
@SpringBootTest
class RecordLockConcurrencyTest {

    @Autowired
    RecordLockService lockService;
    @Autowired
    UserRepository userRepository;
    @Autowired
    BugReportRepository bugReportRepository;

    private Long reportId;

    @AfterEach
    void releaseLock() {
        Long admin = userRepository.findByUsername("adam.admin").orElseThrow().getId();
        lockService.unlock(admin, reportId);
    }

    @Test
    void twoQaLeadsAtOnce_onlyOneGetsTheLock() throws Exception {
        // Arrange
        reportId = bugReportRepository.findAll().stream()
                .filter(bug -> bug.getStatus() == ReportStatus.NEW)
                .map(BugReport::getId)
                .findFirst().orElseThrow();
        Long quinn = userRepository.findByUsername("quinn.qa").orElseThrow().getId();
        Long nadia = userRepository.findByUsername("nadia.qa").orElseThrow().getId();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        // Act
        try {
            Future<String> first = pool.submit(tryLock(start, quinn));
            Future<String> second = pool.submit(tryLock(start, nadia));
            start.countDown();
            List<String> outcomes = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));

            // Assert
            assertThat(outcomes).containsExactlyInAnyOrder("locked", "refused");
        } finally {
            pool.shutdownNow();
        }
    }

    private Callable<String> tryLock(CountDownLatch start, Long userId) {
        return () -> {
            start.await();
            try {
                lockService.lock(userId, reportId);
                return "locked";
            } catch (RecordLockedException ex) {
                return "refused";
            }
        };
    }
}
