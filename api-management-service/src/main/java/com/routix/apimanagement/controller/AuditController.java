
package com.routix.apimanagement.controller;

import com.routix.apimanagement.dto.response.AuditRecordResponse;
import com.routix.apimanagement.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organizations/{organizationId}/audit-logs")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public List<AuditRecordResponse> getAuditRecords(
            @PathVariable Long organizationId) {

        return auditService.getAuditRecords(organizationId);
    }
}
