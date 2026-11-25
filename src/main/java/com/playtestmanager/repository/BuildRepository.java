package com.playtestmanager.repository;

import com.playtestmanager.model.Build;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BuildRepository extends JpaRepository<Build, Long> {

    List<Build> findByGameIdOrderByCreatedAtDesc(Long gameId);

    boolean existsByGameIdAndVersion(Long gameId, String version);
}
