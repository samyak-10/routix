package com.routix.apimanagement.controller;

import com.routix.apimanagement.dto.request.*;
import com.routix.apimanagement.dto.response.ApiRouteResponse;
import com.routix.apimanagement.dto.response.RouteHeaderRuleResponse;
import com.routix.apimanagement.dto.response.RouteVersionResponse;
import com.routix.apimanagement.service.ApiRouteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organizations/{organizationId}/routes")
public class ApiRouteController {

    private final ApiRouteService apiRouteService;

    public ApiRouteController(ApiRouteService apiRouteService) {
        this.apiRouteService = apiRouteService;
    }

    @PostMapping
    public ResponseEntity<ApiRouteResponse> createRoute(
            @PathVariable Long organizationId,
            @Valid @RequestBody CreateApiRouteRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(apiRouteService.createRoute(organizationId, request));
    }

    @GetMapping
    public ResponseEntity<List<ApiRouteResponse>> getRoutes(
            @PathVariable Long organizationId) {

        return ResponseEntity.ok(apiRouteService.getRoutes(organizationId));
    }

    @GetMapping("/{routeId}")
    public ResponseEntity<ApiRouteResponse> getRoute(
            @PathVariable Long organizationId,
            @PathVariable String routeId) {

        return ResponseEntity.ok(
                apiRouteService.getRoute(organizationId, routeId));
    }

    @PutMapping("/{routeId}")
    public ResponseEntity<ApiRouteResponse> updateRoute(
            @PathVariable Long organizationId,
            @PathVariable String routeId,
            @Valid @RequestBody UpdateApiRouteRequest request) {

        return ResponseEntity.ok(
                apiRouteService.updateRoute(organizationId, routeId, request));
    }

    @PatchMapping("/{routeId}/status")
    public ResponseEntity<ApiRouteResponse> updateRouteStatus(
            @PathVariable Long organizationId,
            @PathVariable String routeId,
            @Valid @RequestBody UpdateRouteStatusRequest request) {

        return ResponseEntity.ok(
                apiRouteService.updateRouteStatus(
                        organizationId, routeId, request));
    }

    @GetMapping("/{routeId}/history")
    public ResponseEntity<List<RouteVersionResponse>> getRouteHistory(
            @PathVariable Long organizationId,
            @PathVariable String routeId) {

        return ResponseEntity.ok(
                apiRouteService.getRouteHistory(organizationId, routeId));
    }

    @PostMapping("/{routeId}/header-rules")
    public ResponseEntity<RouteHeaderRuleResponse> createHeaderRule(
            @PathVariable Long organizationId,
            @PathVariable String routeId,
            @Valid @RequestBody CreateRouteHeaderRuleRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(apiRouteService.createHeaderRule(
                        organizationId, routeId, request));
    }

    @GetMapping("/{routeId}/header-rules")
    public ResponseEntity<List<RouteHeaderRuleResponse>> getHeaderRules(
            @PathVariable Long organizationId,
            @PathVariable String routeId) {

        return ResponseEntity.ok(
                apiRouteService.getHeaderRules(organizationId, routeId));
    }

    @PutMapping("/{routeId}/header-rules/{ruleId}")
    public ResponseEntity<RouteHeaderRuleResponse> updateHeaderRule(
            @PathVariable Long organizationId,
            @PathVariable String routeId,
            @PathVariable Long ruleId,
            @Valid @RequestBody UpdateRouteHeaderRuleRequest request) {

        return ResponseEntity.ok(
                apiRouteService.updateHeaderRule(
                        organizationId, routeId, ruleId, request));
    }

    @DeleteMapping("/{routeId}/header-rules/{ruleId}")
    public ResponseEntity<Void> deleteHeaderRule(
            @PathVariable Long organizationId,
            @PathVariable String routeId,
            @PathVariable Long ruleId) {

        apiRouteService.deleteHeaderRule(organizationId, routeId, ruleId);
        return ResponseEntity.noContent().build();
    }
}