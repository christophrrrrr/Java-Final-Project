package com.playtestmanager.repository;

import com.playtestmanager.model.PlaytestSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PlaytestSessionRepository extends JpaRepository<PlaytestSession, Long> {

    List<PlaytestSession> findByPlaytestIdOrderByStartTime(Long playtestId);

    /**
     * Loads the session and locks its row until the transaction ends, so two testers booking the last place
     * at the same moment are handled one after the other and the capacity check stays correct.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PlaytestSession s where s.id = :id")
    Optional<PlaytestSession> findByIdForUpdate(Long id);
}
