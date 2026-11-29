package com.playtestmanager.repository;

import com.playtestmanager.model.Payout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PayoutRepository extends JpaRepository<Payout, Long> {

    boolean existsByBugReportId(Long bugReportId);

    List<Payout> findByFeaturePlaytestIdOrderByIdAsc(Long playtestId);
}
