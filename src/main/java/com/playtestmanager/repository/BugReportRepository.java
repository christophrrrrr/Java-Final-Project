package com.playtestmanager.repository;

import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BugReportRepository extends JpaRepository<BugReport, Long> {

    /** Bugs of every playtest of one build with one status, e.g. the VERIFIED ones for the known-issues list. */
    List<BugReport> findByPlaytestBuildIdAndStatus(Long buildId, ReportStatus status);

    /** The duplicates that point at one original, oldest first. */
    List<BugReport> findByDuplicateOfIdOrderByIdAsc(Long originalId);
}
