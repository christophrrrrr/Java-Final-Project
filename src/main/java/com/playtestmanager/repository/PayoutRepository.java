package com.playtestmanager.repository;

import com.playtestmanager.model.Payout;
import com.playtestmanager.model.PayoutStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PayoutRepository extends JpaRepository<Payout, Long> {

    boolean existsByBugReportId(Long bugReportId);

    List<Payout> findByFeaturePlaytestIdOrderByIdAsc(Long playtestId);

    /** Payouts of a playtest that are not in the given status, e.g. not PAID yet. */
    long countByFeaturePlaytestIdAndStatusNot(Long playtestId, PayoutStatus status);
}
