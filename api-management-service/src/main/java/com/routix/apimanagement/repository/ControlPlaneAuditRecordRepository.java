package com.routix.apimanagement.repository;

import com.routix.apimanagement.entity.ControlPlaneAuditRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ControlPlaneAuditRecordRepository
        extends JpaRepository<ControlPlaneAuditRecord, Long> {

    List<ControlPlaneAuditRecord>
    findByOrganization_IdOrderByCreatedAtDesc(Long organizationId);
}