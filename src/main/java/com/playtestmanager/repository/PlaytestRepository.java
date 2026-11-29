package com.playtestmanager.repository;

import com.playtestmanager.model.Playtest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlaytestRepository extends JpaRepository<Playtest, Long> {

    List<Playtest> findByBuildIdOrderByStartDateDesc(Long buildId);
}
