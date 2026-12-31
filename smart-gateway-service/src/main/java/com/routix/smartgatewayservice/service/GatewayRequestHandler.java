package com.routix.smartgatewayservice.service;

import com.routix.smartgatewayservice.dto.model.CompiledRoute;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Service
public class GatewayRequestHandler {

    private final RouteRegistry routeRegistry;

    public GatewayRequestHandler(RouteRegistry routeRegistry) {
        this.routeRegistry = routeRegistry;
    }

    public CompiledRoute findRoute(String requestPath, String requestMethod) {

        CompiledRoute compiledRoute =
                routeRegistry.findMatchingRoute(requestPath);

        if (compiledRoute == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "No matching route found"
            );
        }

        String method = requestMethod.toUpperCase(Locale.ROOT);

        if (compiledRoute.getRoute().getAllowedMethods() == null ||
                !compiledRoute.getRoute().getAllowedMethods().contains(method)) {

            throw new ResponseStatusException(
                    HttpStatus.METHOD_NOT_ALLOWED,
                    "HTTP method not allowed"
            );
        }

        return compiledRoute;
    }
}