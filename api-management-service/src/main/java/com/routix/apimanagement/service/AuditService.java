
package com.routix.apimanagement.service;

import com.routix.apimanagement.dto.response.AuditRecordResponse;
import com.routix.apimanagement.entity.ControlPlaneAuditRecord;
import com.routix.apimanagement.entity.Organization;
import com.routix.apimanagement.repository.ControlPlaneAuditRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuditService {

    private final ControlPlaneAuditRecordRepository auditRepository;

    public AuditService(
            ControlPlaneAuditRecordRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    public void record(
            Organization organization,
            String actor,
            String action,
            String resourceType,
            String resourceId,
            String result,
            String details) {

        ControlPlaneAuditRecord audit =
                new ControlPlaneAuditRecord();

        audit.setOrganization(organization);
        audit.setActor(actor);
        audit.setAction(action);
        audit.setResourceType(resourceType);
        audit.setResourceId(resourceId);
        audit.setResult(result);
        audit.setDetails(details);

        auditRepository.save(audit);
    }

    @Transactional(readOnly = true)
    public List<AuditRecordResponse> getAuditRecords(Long organizationId) {

        return auditRepository
                .findByOrganization_IdOrderByCreatedAtDesc(organizationId)
                .stream()
                .map(record -> {

                    AuditRecordResponse response =
                            new AuditRecordResponse();

                    response.setId(record.getId());

                    response.setOrganizationId(
                            record.getOrganization() != null
                                    ? record.getOrganization().getId()
                                    : null
                    );

                    response.setActor(record.getActor());
                    response.setAction(record.getAction());
                    response.setResourceType(record.getResourceType());
                    response.setResourceId(record.getResourceId());
                    response.setCorrelationId(record.getCorrelationId());
                    response.setDurationMs(record.getDurationMs());
                    response.setResult(record.getResult());
                    response.setDetails(record.getDetails());
                    response.setCreatedAt(record.getCreatedAt());

                    return response;
                })
                .toList();
    }
}
