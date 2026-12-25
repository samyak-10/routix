package com.routix.apimanagement.controller;

import com.routix.apimanagement.service.OrganizationService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.routix.apimanagement.dto.request.CreateOrganizationRequest;
import com.routix.apimanagement.dto.response.OrganizationResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import com.routix.apimanagement.dto.request.UpdateOrganizationRequest;
import org.springframework.web.bind.annotation.PutMapping;
import com.routix.apimanagement.dto.request.UpdateOrganizationStatusRequest;
import org.springframework.web.bind.annotation.PatchMapping;

@RestController
@RequestMapping("/api/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(
            OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @PostMapping
    public ResponseEntity<OrganizationResponse> createOrganization(
            @Valid @RequestBody CreateOrganizationRequest request) {

        OrganizationResponse response =
                organizationService.createOrganization(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping
    public ResponseEntity<List<OrganizationResponse>> getAllOrganizations() {

        List<OrganizationResponse> organizations =
                organizationService.getAllOrganizations();

        return ResponseEntity.ok(organizations);
    }

    @GetMapping("/{slug}")
    public ResponseEntity<OrganizationResponse> getOrganizationBySlug(
            @PathVariable String slug) {

        OrganizationResponse response =
                organizationService.getOrganizationBySlug(slug);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{slug}")
    public ResponseEntity<OrganizationResponse> updateOrganization(
            @PathVariable String slug,
            @Valid @RequestBody UpdateOrganizationRequest request) {

        OrganizationResponse response =
                organizationService.updateOrganization(slug, request);

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{slug}/status")
    public ResponseEntity<OrganizationResponse> updateOrganizationStatus(
            @PathVariable String slug,
            @Valid @RequestBody UpdateOrganizationStatusRequest request) {

        OrganizationResponse response =
                organizationService.updateOrganizationStatus(slug, request);

        return ResponseEntity.ok(response);
    }
}