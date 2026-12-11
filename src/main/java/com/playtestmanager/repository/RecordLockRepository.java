package com.playtestmanager.repository;

import com.playtestmanager.model.RecordLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface RecordLockRepository extends JpaRepository<RecordLock, Long> {

    /**
     * The report's lock row, locked in the database until the transaction ends (SELECT ... FOR UPDATE), so two
     * requests cannot both read "expired" and both take it over.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RecordLock> findForUpdateByReportId(Long reportId);

    Optional<RecordLock> findByReportId(Long reportId);
}
