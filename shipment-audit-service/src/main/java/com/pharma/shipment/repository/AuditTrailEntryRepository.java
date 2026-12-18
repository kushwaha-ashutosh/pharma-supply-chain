package com.pharma.shipment.repository;

import com.pharma.shipment.domain.AuditTrailEntry;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditTrailEntryRepository extends JpaRepository<AuditTrailEntry, UUID> {
    List<AuditTrailEntry> findAllByOrderByRecordedAtDesc();
}