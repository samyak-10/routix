
package com.routix.smartgatewayservice.service;

import com.routix.smartgatewayservice.dto.model.CompiledRoute;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class RouteRegistry {

    private final AtomicReference<List<CompiledRoute>> routes =
            new AtomicReference<>(List.of());

    public void updateRoutes(List<CompiledRoute> newRoutes) {

        List<CompiledRoute> sortedRoutes = newRoutes.stream()
                .sorted(Comparator.comparing(
                        CompiledRoute::getPathPattern,
                        org.springframework.web.util.pattern.PathPattern.SPECIFICITY_COMPARATOR
                ))
                .toList();

        routes.set(sortedRoutes);
    }

    public CompiledRoute findMatchingRoute(String requestPath) {

        return routes.get()
                .stream()
                .filter(route -> route.matches(requestPath))// here we matching with compiled route nto with GateWay route
                .findFirst()
                .orElse(null);
    }

    public List<CompiledRoute> getAllRoutes() {
        return routes.get();
    }
}
