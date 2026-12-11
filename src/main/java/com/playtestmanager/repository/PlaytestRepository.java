package com.playtestmanager.repository;

import com.playtestmanager.model.Playtest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PlaytestRepository extends JpaRepository<Playtest, Long> {

    List<Playtest> findByBuildIdOrderByStartDateDesc(Long buildId);

    /**
     * Loads the playtest and locks its row until the transaction ends. Closing a playtest and creating a payout
     * for it both take this lock, so a payout can never slip in while the playtest is being closed, and two
     * payouts for the same pot are checked against it one after the other.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Playtest p where p.id = :id")
    Optional<Playtest> findByIdForUpdate(Long id);

    /** Same lock as {@link #findByIdForUpdate}, found through one of the playtest's reports. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Playtest p where p.id = (select r.playtest.id from Report r where r.id = :reportId)")
    Optional<Playtest> findByReportIdForUpdate(Long reportId);
}
