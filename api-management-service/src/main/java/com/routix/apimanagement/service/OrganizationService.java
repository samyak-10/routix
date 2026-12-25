package com.routix.apimanagement.service;

import com.routix.apimanagement.entity.Organization;
import com.routix.apimanagement.entity.OrganizationStatus;
import com.routix.apimanagement.repository.OrganizationRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import java.util.List;
import com.routix.apimanagement.dto.response.OrganizationResponse;
import com.routix.apimanagement.dto.request.CreateOrganizationRequest;
import org.springframework.transaction.annotation.Transactional;
import com.routix.apimanagement.exception.OrganizationAlreadyExistsException;
import com.routix.apimanagement.exception.OrganizationNotFoundException;
import com.routix.apimanagement.dto.request.UpdateOrganizationRequest;
import com.routix.apimanagement.dto.request.UpdateOrganizationStatusRequest;
import com.routix.apimanagement.entity.OrganizationStatus;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final EntityManager entityManager;
    private final AuditService auditService;

    public OrganizationService(
            OrganizationRepository organizationRepository,
            EntityManager entityManager, AuditService auditService) {

        this.organizationRepository = organizationRepository;
        this.entityManager = entityManager;
        this.auditService = auditService;
    }

    //create organization and check slug duplicacy
    @Transactional
    public OrganizationResponse createOrganization(
            CreateOrganizationRequest request) {

        if (organizationRepository.existsBySlug(request.getSlug())) {
            throw new OrganizationAlreadyExistsException(
                    "Organization with this slug already exists");
        }

        Organization organization = new Organization();

        organization.setName(request.getName());
        organization.setSlug(request.getSlug());
        organization.setStatus(OrganizationStatus.ACTIVE);

        Organization savedOrganization =
                organizationRepository.saveAndFlush(organization);

        entityManager.refresh(savedOrganization);

        auditService.record(
                savedOrganization,
                "LOCAL_TEST",
                "ORGANIZATION_CREATED",
                "ORGANIZATION",
                String.valueOf(savedOrganization.getId()),
                "SUCCESS",
                "Organization created"
        );

        return mapToResponse(savedOrganization);
    }

    //take list of organization
    public List<OrganizationResponse> getAllOrganizations() {

        List<Organization> organizations =
                organizationRepository.findAll();

        return organizations.stream()
                .map(this::mapToResponse)
                .toList();
    }

    // find organization by slug
    public OrganizationResponse getOrganizationBySlug(String slug) {

        Organization organization = organizationRepository
                .findBySlug(slug)
                .orElseThrow(() -> new OrganizationNotFoundException(
                        "Organization not found with slug: " + slug));

        return mapToResponse(organization);
    }

    // (Organization Enitty) ----> (organization Response Dto)
    private OrganizationResponse mapToResponse(
            Organization organization) {

        OrganizationResponse response = new OrganizationResponse();

        response.setId(organization.getId());
        response.setName(organization.getName());
        response.setSlug(organization.getSlug());
        response.setStatus(organization.getStatus());
        response.setCreatedAt(organization.getCreatedAt());
        response.setUpdatedAt(organization.getUpdatedAt());

        return response;
    }

    //update request put
    @Transactional
    public OrganizationResponse updateOrganization(
            String slug, UpdateOrganizationRequest request) {

        Organization organization = organizationRepository
                .findBySlug(slug)
                .orElseThrow(() -> new OrganizationNotFoundException(
                        "Organization not found with slug: " + slug));

        organization.setName(request.getName());

        Organization updatedOrganization =
                organizationRepository.saveAndFlush(organization);

        entityManager.refresh(updatedOrganization);

        auditService.record(
                updatedOrganization,
                "LOCAL_TEST",
                "ORGANIZATION_UPDATED",
                "ORGANIZATION",
                String.valueOf(updatedOrganization.getId()),
                "SUCCESS",
                "Organization name updated"
        );

        return mapToResponse(updatedOrganization);
    }

    //update status patch request
    @Transactional
    public OrganizationResponse updateOrganizationStatus(
            String slug, UpdateOrganizationStatusRequest request) {

        Organization organization = organizationRepository
                .findBySlug(slug)
                .orElseThrow(() -> new OrganizationNotFoundException(
                        "Organization not found with slug: " + slug));

        organization.setStatus(request.getStatus());

        Organization updatedOrganization =
                organizationRepository.saveAndFlush(organization);

        entityManager.refresh(updatedOrganization);

        auditService.record(
                updatedOrganization,
                "LOCAL_TEST",
                "ORGANIZATION_STATUS_UPDATED",
                "ORGANIZATION",
                String.valueOf(updatedOrganization.getId()),
                "SUCCESS",
                "Organization status changed to: " + updatedOrganization.getStatus()
        );

        return mapToResponse(updatedOrganization);
    }
}