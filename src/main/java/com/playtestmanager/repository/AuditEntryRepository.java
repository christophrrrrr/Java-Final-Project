package com.playtestmanager.repository;

import com.playtestmanager.model.AuditEntry;
import com.playtestmanager.model.AuditRecordType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {

    List<AuditEntry> findByRecordTypeAndRecordIdOrderByChangedAtAscIdAsc(AuditRecordType recordType, Long recordId);

    List<AuditEntry> findTop100ByOrderByChangedAtDescIdDesc();
}
