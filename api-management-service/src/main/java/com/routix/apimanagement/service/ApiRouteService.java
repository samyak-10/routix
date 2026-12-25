package com.routix.apimanagement.service;

import com.routix.apimanagement.dto.request.*;
import com.routix.apimanagement.dto.response.ApiRouteResponse;
import com.routix.apimanagement.dto.response.RouteVersionResponse;
import com.routix.apimanagement.entity.*;
import com.routix.apimanagement.event.RouteConfigurationChangedEvent;
import com.routix.apimanagement.exception.HeaderRuleNotFoundException;
import com.routix.apimanagement.exception.RouteNotFoundException;
import com.routix.apimanagement.repository.*;
import jakarta.persistence.EntityManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.routix.apimanagement.dto.response.RouteHeaderRuleResponse;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.ObjectMapper;

import com.routix.apimanagement.entity.ControlPlaneAuditRecord;
import com.routix.apimanagement.entity.Organization;
import com.routix.apimanagement.repository.ControlPlaneAuditRecordRepository;
import org.springframework.stereotype.Service;

@Service
public class ApiRouteService {

    private static final Set<String> SUPPORTED_METHODS = Set.of(
            "GET", "POST", "PUT", "PATCH",
            "DELETE", "HEAD", "OPTIONS"
    );

    private final ApiRouteRepository apiRouteRepository;
    private final OrganizationRepository organizationRepository;
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;
    private final RouteConfigurationVersionRepository routeConfigurationVersionRepository;
    private final RouteHeaderRuleRepository routeHeaderRuleRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final AuditService auditService;

    public ApiRouteService(
            ApiRouteRepository apiRouteRepository,
            OrganizationRepository organizationRepository,
            EntityManager entityManager,
            ObjectMapper objectMapper,
            RouteConfigurationVersionRepository routeConfigurationVersionRepository,
            RouteHeaderRuleRepository routeHeaderRuleRepository,
            ApplicationEventPublisher applicationEventPublisher, AuditService auditService) {

        this.apiRouteRepository = apiRouteRepository;
        this.organizationRepository = organizationRepository;
        this.entityManager = entityManager;
        this.objectMapper = objectMapper;
        this.routeConfigurationVersionRepository = routeConfigurationVersionRepository;
        this.routeHeaderRuleRepository = routeHeaderRuleRepository;
        this.applicationEventPublisher = applicationEventPublisher;
        this.auditService = auditService;
    }

    @Transactional
    public ApiRouteResponse createRoute(
            Long organizationId,
            CreateApiRouteRequest request) {

        Organization organization = organizationRepository
                .findById(organizationId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Organization not found"
                ));

        if (organization.getStatus() != OrganizationStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Organization is inactive"
            );
        }

        if (apiRouteRepository
                .existsByOrganization_IdAndRouteId(
                        organizationId, request.getRouteId())) {

            throw new IllegalArgumentException(
                    "Route ID already exists in this organization"
            );
        }

        Set<String> methods = request.getAllowedMethods()
                .stream()
                .map(method -> method.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());

        if (!SUPPORTED_METHODS.containsAll(methods)) {
            throw new IllegalArgumentException(
                    "Unsupported HTTP method"
            );
        }

        ApiRoute route = new ApiRoute();

        route.setOrganization(organization);
        route.setRouteId(request.getRouteId());
        route.setName(request.getName());
        route.setPathPattern(request.getPathPattern());
        route.setTargetBaseUrl(request.getTargetBaseUrl());
        route.setTargetPathPrefix(request.getTargetPathPrefix());
        route.setAllowedMethods(methods);
        route.setRequestsPerMinute(request.getRequestsPerMinute());
        route.setResponseTimeoutMs(request.getResponseTimeoutMs());
        route.setIdempotencyEnabled(request.isIdempotencyEnabled());
        route.setActive(true);
        route.setConfigurationVersion(1L);

        ApiRoute savedRoute = apiRouteRepository.saveAndFlush(route);
        entityManager.refresh(savedRoute);

        saveConfigurationVersion(savedRoute, "CREATED");

        applicationEventPublisher.publishEvent(
                new RouteConfigurationChangedEvent(
                        organizationId,
                        savedRoute.getRouteId(),
                        savedRoute.getConfigurationVersion(),
                        "CREATED",
                        Instant.now()
                )
        );

        auditService.record(
                organization,
                "LOCAL_TEST",
                "CREATE",
                "API_ROUTE",
                savedRoute.getRouteId(),
                "SUCCESS",
                "Route created successfully"
        );

        return mapToResponse(savedRoute);
    }

    @Transactional(readOnly = true)
    public List<ApiRouteResponse> getRoutes(Long organizationId) {

        return apiRouteRepository
                .findByOrganization_Id(organizationId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private ApiRouteResponse mapToResponse(ApiRoute route) {

        ApiRouteResponse response = new ApiRouteResponse();

        response.setId(route.getId());
        response.setOrganizationId(route.getOrganization().getId());
        response.setRouteId(route.getRouteId());
        response.setName(route.getName());
        response.setPathPattern(route.getPathPattern());
        response.setTargetBaseUrl(route.getTargetBaseUrl());
        response.setTargetPathPrefix(route.getTargetPathPrefix());
        response.setAllowedMethods(Set.copyOf(route.getAllowedMethods()));
        response.setRequestsPerMinute(route.getRequestsPerMinute());
        response.setResponseTimeoutMs(route.getResponseTimeoutMs());
        response.setIdempotencyEnabled(route.isIdempotencyEnabled());
        response.setActive(route.isActive());
        response.setConfigurationVersion(route.getConfigurationVersion());
        response.setCreatedAt(route.getCreatedAt());
        response.setUpdatedAt(route.getUpdatedAt());

        response.setHeaderRules(
                routeHeaderRuleRepository
                        .findByApiRoute_Id(route.getId())
                        .stream()
                        .map(this::mapHeaderRuleToResponse)
                        .toList()
        );

        return response;
    }

    @Transactional(readOnly = true)
    public ApiRouteResponse getRoute(
            Long organizationId, String routeId) {

        ApiRoute route = apiRouteRepository
                .findByOrganization_IdAndRouteId(
                        organizationId, routeId
                )
                .orElseThrow(() -> new RouteNotFoundException(routeId));

        return mapToResponse(route);
    }
    private void saveConfigurationVersion(
            ApiRoute route, String changeType) {

        String snapshot = objectMapper.writeValueAsString(
                mapToResponse(route)
        );

        RouteConfigurationVersion version =
                new RouteConfigurationVersion();

        version.setOrganization(route.getOrganization());
        version.setApiRoute(route);
        version.setVersionNumber(
                route.getConfigurationVersion()
        );
        version.setChangeType(changeType);
        version.setConfigurationSnapshot(snapshot);

        routeConfigurationVersionRepository.save(version);
    }

    @Transactional
    public ApiRouteResponse updateRoute(
            Long organizationId,
            String routeId,
            UpdateApiRouteRequest request) {

        ApiRoute route = apiRouteRepository
                .findByOrganization_IdAndRouteId(
                        organizationId, routeId
                )
                .orElseThrow(() -> new RouteNotFoundException(routeId));

        Set<String> methods = request.getAllowedMethods()
                .stream()
                .map(method -> method.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());

        if (!SUPPORTED_METHODS.containsAll(methods)) {
            throw new IllegalArgumentException(
                    "Unsupported HTTP method"
            );
        }

        route.setName(request.getName());
        route.setPathPattern(request.getPathPattern());
        route.setTargetBaseUrl(request.getTargetBaseUrl());
        route.setTargetPathPrefix(request.getTargetPathPrefix());
        route.setAllowedMethods(methods);
        route.setRequestsPerMinute(request.getRequestsPerMinute());
        route.setResponseTimeoutMs(request.getResponseTimeoutMs());
        route.setIdempotencyEnabled(request.isIdempotencyEnabled());

        route.setConfigurationVersion(
                route.getConfigurationVersion() + 1
        );

        ApiRoute savedRoute = apiRouteRepository.saveAndFlush(route);

        entityManager.refresh(savedRoute);

        saveConfigurationVersion(savedRoute, "UPDATED");

        applicationEventPublisher.publishEvent(
                new RouteConfigurationChangedEvent(
                        organizationId,
                        savedRoute.getRouteId(),
                        savedRoute.getConfigurationVersion(),
                        "UPDATED",
                        Instant.now()
                )
        );
        auditService.record(
                savedRoute.getOrganization(),
                "LOCAL_TEST",
                "UPDATE",
                "API_ROUTE",
                savedRoute.getRouteId(),
                "SUCCESS",
                "Route updated successfully"
        );

        return mapToResponse(savedRoute);
    }


    @Transactional
    public ApiRouteResponse updateRouteStatus(
            Long organizationId,
            String routeId,
            UpdateRouteStatusRequest request) {

        ApiRoute route = apiRouteRepository
                .findByOrganization_IdAndRouteId(
                        organizationId, routeId
                )
                .orElseThrow(() -> new RouteNotFoundException(routeId));

        if (route.isActive() == request.getActive()) {
            return mapToResponse(route);
        }

        route.setActive(request.getActive());

        route.setConfigurationVersion(
                route.getConfigurationVersion() + 1
        );

        ApiRoute savedRoute = apiRouteRepository.saveAndFlush(route);

        entityManager.refresh(savedRoute);

        String changeType = savedRoute.isActive()
                ? "ACTIVATED"
                : "DEACTIVATED";

        saveConfigurationVersion(savedRoute, changeType);

        applicationEventPublisher.publishEvent(
                new RouteConfigurationChangedEvent(
                        organizationId,
                        savedRoute.getRouteId(),
                        savedRoute.getConfigurationVersion(),
                        changeType,
                        Instant.now()
                )
        );

        auditService.record(
                savedRoute.getOrganization(),
                "LOCAL_TEST",
                changeType,
                "API_ROUTE",
                savedRoute.getRouteId(),
                "SUCCESS",
                "Route status changed successfully"
        );

        return mapToResponse(savedRoute);
    }

    @Transactional(readOnly = true)
    public List<RouteVersionResponse> getRouteHistory(
            Long organizationId, String routeId) {

        ApiRoute route = apiRouteRepository
                .findByOrganization_IdAndRouteId(
                        organizationId, routeId
                )
                .orElseThrow(() ->
                        new RouteNotFoundException(routeId));

        return routeConfigurationVersionRepository
                .findByApiRoute_IdOrderByVersionNumberDesc(
                        route.getId()
                )
                .stream()
                .map(version -> {

                    RouteVersionResponse response =
                            new RouteVersionResponse();

                    response.setVersionNumber(
                            version.getVersionNumber()
                    );
                    response.setChangeType(version.getChangeType());
                    response.setConfigurationSnapshot(
                            version.getConfigurationSnapshot()
                    );
                    response.setCreatedAt(version.getCreatedAt());

                    return response;
                })
                .toList();
    }


    private static final Set<String> SUPPORTED_DIRECTIONS =
            Set.of("REQUEST", "RESPONSE");

    private static final Set<String> SUPPORTED_ACTIONS =
            Set.of("SET", "REMOVE");

    @Transactional
    public RouteHeaderRuleResponse createHeaderRule(
            Long organizationId,
            String routeId,
            CreateRouteHeaderRuleRequest request) {

        ApiRoute route = apiRouteRepository
                .findByOrganization_IdAndRouteId(
                        organizationId, routeId
                )
                .orElseThrow(() ->
                        new RouteNotFoundException(routeId));

        String direction = request.getDirection()
                .trim()
                .toUpperCase(Locale.ROOT);

        String action = request.getAction()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!SUPPORTED_DIRECTIONS.contains(direction)) {
            throw new IllegalArgumentException(
                    "Invalid header direction"
            );
        }

        if (!SUPPORTED_ACTIONS.contains(action)) {
            throw new IllegalArgumentException(
                    "Invalid header action"
            );
        }

        if ("SET".equals(action)
                && (request.getHeaderValue() == null
                || request.getHeaderValue().isBlank())) {

            throw new IllegalArgumentException(
                    "Header value is required for SET"
            );
        }

        RouteHeaderRule rule = new RouteHeaderRule();

        rule.setApiRoute(route);
        rule.setDirection(direction);
        rule.setAction(action);
        rule.setHeaderName(request.getHeaderName());
        rule.setHeaderValue(
                "REMOVE".equals(action)
                        ? null
                        : request.getHeaderValue()
        );

        RouteHeaderRule savedRule =
                routeHeaderRuleRepository.saveAndFlush(rule);

        entityManager.refresh(savedRule);

// Increment the route configuration version
        route.setConfigurationVersion(
                route.getConfigurationVersion() + 1
        );

        ApiRoute savedRoute =
                apiRouteRepository.saveAndFlush(route);

        entityManager.refresh(savedRoute);

// Save the complete configuration snapshot
        saveConfigurationVersion(
                savedRoute,
                "HEADER_RULE_ADDED"
        );

        applicationEventPublisher.publishEvent(
                new RouteConfigurationChangedEvent(
                        organizationId,
                        savedRoute.getRouteId(),
                        savedRoute.getConfigurationVersion(),
                        "HEADER_RULE_ADDED",
                        Instant.now()
                )
        );

        auditService.record(
                savedRoute.getOrganization(),
                "LOCAL_TEST",
                "CREATE",
                "ROUTE_HEADER_RULE",
                savedRule.getId().toString(),
                "SUCCESS",
                "Header rule added to route " + savedRoute.getRouteId()
        );

        return mapHeaderRuleToResponse(savedRule);
    }
    private RouteHeaderRuleResponse mapHeaderRuleToResponse(
            RouteHeaderRule rule) {

        RouteHeaderRuleResponse response =
                new RouteHeaderRuleResponse();

        response.setId(rule.getId());
        response.setDirection(rule.getDirection());
        response.setAction(rule.getAction());
        response.setHeaderName(rule.getHeaderName());
        response.setHeaderValue(rule.getHeaderValue());
        response.setCreatedAt(rule.getCreatedAt());
        response.setUpdatedAt(rule.getUpdatedAt());

        return response;
    }

    @Transactional(readOnly = true)
    public List<RouteHeaderRuleResponse> getHeaderRules(
            Long organizationId, String routeId) {

        ApiRoute route = apiRouteRepository
                .findByOrganization_IdAndRouteId(
                        organizationId, routeId
                )
                .orElseThrow(() ->
                        new RouteNotFoundException(routeId));

        return routeHeaderRuleRepository
                .findByApiRoute_Id(route.getId())
                .stream()
                .map(this::mapHeaderRuleToResponse)
                .toList();
    }

    @Transactional
    public void deleteHeaderRule(
            Long organizationId,
            String routeId,
            Long ruleId) {

        ApiRoute route = apiRouteRepository
                .findByOrganization_IdAndRouteId(
                        organizationId, routeId
                )
                .orElseThrow(() ->
                        new RouteNotFoundException(routeId));

        RouteHeaderRule rule = routeHeaderRuleRepository
                .findByIdAndApiRoute_Id(ruleId, route.getId())
                .orElseThrow(() ->
                        new HeaderRuleNotFoundException(ruleId));

        routeHeaderRuleRepository.delete(rule);
        routeHeaderRuleRepository.flush();

        route.setConfigurationVersion(
                route.getConfigurationVersion() + 1
        );

        ApiRoute savedRoute =
                apiRouteRepository.saveAndFlush(route);

        entityManager.refresh(savedRoute);

        saveConfigurationVersion(
                savedRoute, "HEADER_RULE_REMOVED"
        );

        applicationEventPublisher.publishEvent(
                new RouteConfigurationChangedEvent(
                        organizationId,
                        savedRoute.getRouteId(),
                        savedRoute.getConfigurationVersion(),
                        "HEADER_RULE_REMOVED",
                        Instant.now()
                )
        );

        auditService.record(
                savedRoute.getOrganization(),
                "LOCAL_TEST",
                "DELETE",
                "ROUTE_HEADER_RULE",
                ruleId.toString(),
                "SUCCESS",
                "Header rule removed from route " + savedRoute.getRouteId()
        );
    }

    @Transactional
    public RouteHeaderRuleResponse updateHeaderRule(
            Long organizationId,
            String routeId,
            Long ruleId,
            UpdateRouteHeaderRuleRequest request) {

        ApiRoute route = apiRouteRepository
                .findByOrganization_IdAndRouteId(
                        organizationId, routeId
                )
                .orElseThrow(() ->
                        new RouteNotFoundException(routeId));

        RouteHeaderRule rule = routeHeaderRuleRepository
                .findByIdAndApiRoute_Id(ruleId, route.getId())
                .orElseThrow(() ->
                        new HeaderRuleNotFoundException(ruleId));

        String direction = request.getDirection()
                .trim()
                .toUpperCase(Locale.ROOT);

        String action = request.getAction()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!SUPPORTED_DIRECTIONS.contains(direction)) {
            throw new IllegalArgumentException(
                    "Invalid header direction"
            );
        }

        if (!SUPPORTED_ACTIONS.contains(action)) {
            throw new IllegalArgumentException(
                    "Invalid header action"
            );
        }

        if ("SET".equals(action)
                && (request.getHeaderValue() == null
                || request.getHeaderValue().isBlank())) {

            throw new IllegalArgumentException(
                    "Header value is required for SET"
            );
        }

        rule.setDirection(direction);
        rule.setAction(action);
        rule.setHeaderName(request.getHeaderName());

        rule.setHeaderValue(
                "REMOVE".equals(action)
                        ? null
                        : request.getHeaderValue()
        );

        RouteHeaderRule savedRule =
                routeHeaderRuleRepository.saveAndFlush(rule);

        entityManager.refresh(savedRule);

        route.setConfigurationVersion(
                route.getConfigurationVersion() + 1
        );

        ApiRoute savedRoute =
                apiRouteRepository.saveAndFlush(route);

        entityManager.refresh(savedRoute);

        saveConfigurationVersion(
                savedRoute, "HEADER_RULE_UPDATED"
        );

        applicationEventPublisher.publishEvent(
                new RouteConfigurationChangedEvent(
                        organizationId,
                        savedRoute.getRouteId(),
                        savedRoute.getConfigurationVersion(),
                        "HEADER_RULE_UPDATED",
                        Instant.now()
                )
        );

        auditService.record(
                savedRoute.getOrganization(),
                "LOCAL_TEST",
                "UPDATE",
                "ROUTE_HEADER_RULE",
                savedRule.getId().toString(),
                "SUCCESS",
                "Header rule updated for route " + savedRoute.getRouteId()
        );

        return mapHeaderRuleToResponse(savedRule);
    }





}