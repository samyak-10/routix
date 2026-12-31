
package com.routix.smartgatewayservice.config;

import com.routix.smartgatewayservice.client.ManagementApiClient;
import com.routix.smartgatewayservice.dto.model.CompiledRoute;
import com.routix.smartgatewayservice.dto.model.GatewayRoute;
import com.routix.smartgatewayservice.dto.model.OrganizationResponse;
import com.routix.smartgatewayservice.service.RouteRegistry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.ArrayList;
import java.util.List;

@Component
public class GatewayConfigurationLoader implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(GatewayConfigurationLoader.class);

    private final ManagementApiClient managementApiClient;
    private final RouteRegistry routeRegistry;

    private final PathPatternParser pathPatternParser =
            new PathPatternParser();

    public GatewayConfigurationLoader(
            ManagementApiClient managementApiClient,
            RouteRegistry routeRegistry) {

        this.managementApiClient = managementApiClient;
        this.routeRegistry = routeRegistry;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Starting gateway configuration loading...");

        loadConfigurations();
    }

    public void loadConfigurations() {

        List<CompiledRoute> compiledRoutes = new ArrayList<>();

        // Fetch active organizations from AMS
        List<OrganizationResponse> organizations =
                managementApiClient.getActiveOrganizations();

        log.info("Active organizations fetched: {}", organizations.size());

        // Fetch routes belonging to each active organization
        for (OrganizationResponse organization : organizations) {

            log.info(
                    "Loading routes for organization: {} (ID: {})",
                    organization.getName(),
                    organization.getId()
            );

            List<GatewayRoute> routes =
                    managementApiClient.getActiveRoutes(organization.getId());

            log.info(
                    "Routes fetched for organization {}: {}",
                    organization.getId(),
                    routes.size()
            );

            // Compile route path patterns
            for (GatewayRoute route : routes) {

                PathPattern pathPattern =
                        pathPatternParser.parse(route.getPathPattern());

                CompiledRoute compiledRoute =
                        new CompiledRoute(route, pathPattern);

                compiledRoutes.add(compiledRoute);

                log.info(
                        "Route compiled: {} -> {}",
                        route.getPathPattern(),
                        route.getTargetBaseUrl()
                );
            }
        }

        // Register all compiled routes
        routeRegistry.updateRoutes(compiledRoutes);

        log.info(
                "Total compiled routes registered: {}",
                compiledRoutes.size()
        );

        log.info("Gateway configuration loading completed successfully.");
    }
}
