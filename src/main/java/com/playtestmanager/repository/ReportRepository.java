package com.playtestmanager.repository;

import com.playtestmanager.model.Report;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Bug and feedback reports together. */
public interface ReportRepository extends JpaRepository<Report, Long> {

    List<Report> findByPlaytestIdOrderBySubmittedAtAscIdAsc(Long playtestId);
}
