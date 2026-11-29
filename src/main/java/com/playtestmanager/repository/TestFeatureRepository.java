package com.playtestmanager.repository;

import com.playtestmanager.model.TestFeature;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TestFeatureRepository extends JpaRepository<TestFeature, Long> {

    List<TestFeature> findByPlaytestIdOrderByIdAsc(Long playtestId);
}
