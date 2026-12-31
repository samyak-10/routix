
package com.routix.apimanagement.service;

import com.routix.apimanagement.dto.request.CreateManagementUserRequest;
import com.routix.apimanagement.dto.response.ManagementUserResponse;
import com.routix.apimanagement.entity.ManagementUser;
import com.routix.apimanagement.entity.Organization;
import com.routix.apimanagement.entity.OrganizationStatus;
import com.routix.apimanagement.entity.Role;
import com.routix.apimanagement.exception.ManagementUserNotFoundException;
import com.routix.apimanagement.exception.OrganizationNotFoundException;
import com.routix.apimanagement.exception.UsernameAlreadyExistsException;
import com.routix.apimanagement.repository.ManagementUserRepository;
import com.routix.apimanagement.repository.OrganizationRepository;
import com.routix.apimanagement.repository.RoleRepository;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ManagementUserService {

    private final ManagementUserRepository managementUserRepository;
    private final OrganizationRepository organizationRepository;
    private final RoleRepository roleRepository;
    private final EntityManager entityManager;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public ManagementUserService(
            ManagementUserRepository managementUserRepository,
            OrganizationRepository organizationRepository,
            RoleRepository roleRepository,
            EntityManager entityManager,
            AuditService auditService,
            PasswordEncoder passwordEncoder
    ) {

        this.managementUserRepository = managementUserRepository;
        this.organizationRepository = organizationRepository;
        this.roleRepository = roleRepository;
        this.entityManager = entityManager;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<ManagementUserResponse> getAllUsers() {

        return managementUserRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ManagementUserResponse getUserById(Long id) {

        ManagementUser user = managementUserRepository.findById(id)
                .orElseThrow(() -> new ManagementUserNotFoundException(id));

        return mapToResponse(user);
    }

    private ManagementUserResponse mapToResponse(ManagementUser user) {

        ManagementUserResponse response = new ManagementUserResponse();

        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setEnabled(user.isEnabled());

        if (user.getOrganization() != null) {
            response.setOrganizationId(user.getOrganization().getId());
        }

        response.setRole(user.getRole().getName());
        response.setCreatedAt(user.getCreatedAt());
        response.setUpdatedAt(user.getUpdatedAt());

        return response;
    }

    private void validateUsername(String username) {

        if (managementUserRepository.existsByUsername(username)) {
            throw new UsernameAlreadyExistsException(username);
        }
    }

    private Organization findOrganization(Long organizationId) {

        Organization organization = organizationRepository
                .findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(
                        "Organization not found with ID: " + organizationId
                ));

        if (organization.getStatus() != OrganizationStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Organization is inactive"
            );
        }

        return organization;
    }

    private Role findRole(String roleName) {

        return roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Role not found"
                ));
    }

    private Organization resolveOrganization(
            String roleName,
            Long organizationId
    ) {

        if ("PLATFORM_ADMIN".equals(roleName)) {

            if (organizationId != null) {
                throw new IllegalArgumentException(
                        "Platform admin cannot belong to an organization"
                );
            }

            return null;
        }

        if ("TENANT_ADMIN".equals(roleName)) {

            if (organizationId == null) {
                throw new IllegalArgumentException(
                        "Organization is required for tenant admin"
                );
            }

            return findOrganization(organizationId);
        }

        throw new IllegalArgumentException(
                "Invalid management user role"
        );
    }

    private ManagementUser prepareManagementUser(
            CreateManagementUserRequest request
    ) {

        String roleName = request.getRole().trim().toUpperCase();

        validateUsername(request.getUsername());

        Organization organization = resolveOrganization(
                roleName,
                request.getOrganizationId()
        );

        Role role = findRole(roleName);

        ManagementUser user = new ManagementUser();

        user.setUsername(request.getUsername());
        user.setPasswordHash(
                passwordEncoder.encode(request.getPassword())
        );
        user.setOrganization(organization);
        user.setRole(role);
        user.setEnabled(true);

        return user;
    }

    @Transactional
    public ManagementUserResponse createManagementUser(
            CreateManagementUserRequest request
    ) {

        ManagementUser user = prepareManagementUser(request);

        ManagementUser savedUser =
                managementUserRepository.saveAndFlush(user);

        entityManager.refresh(savedUser);

        auditService.record(
                savedUser.getOrganization(),
                "LOCAL_TEST",
                "MANAGEMENT_USER_CREATED",
                "MANAGEMENT_USER",
                String.valueOf(savedUser.getId()),
                "SUCCESS",
                "Management user created: " + savedUser.getUsername()
        );

        return mapToResponse(savedUser);
    }

    private ManagementUserResponse persistManagementUser(
            ManagementUser user
    ) {

        ManagementUser savedUser =
                managementUserRepository.saveAndFlush(user);

        entityManager.refresh(savedUser);

        return mapToResponse(savedUser);
    }
}
