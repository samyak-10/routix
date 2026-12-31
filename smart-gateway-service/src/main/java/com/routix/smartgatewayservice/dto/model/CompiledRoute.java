
package com.routix.smartgatewayservice.dto.model;

import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

public class CompiledRoute {

    private final GatewayRoute route;
    private final PathPattern pathPattern;
    private final PathPattern prefixPattern;

    public CompiledRoute(GatewayRoute route, PathPattern pathPattern) {
        this.route = route;
        this.pathPattern = pathPattern;

        String pattern = route.getPathPattern();

        if (pattern.endsWith("/**")) {
            pattern = pattern.substring(0, pattern.length() - 3);
        }

        this.prefixPattern = PathPatternParser.defaultInstance.parse(pattern);
    }

    public GatewayRoute getRoute() {
        return route;
    }

    public PathPattern getPathPattern() {
        return pathPattern;
    }

    public boolean matches(String requestPath) {
        return pathPattern.matches(PathContainer.parsePath(requestPath));
    }

    public String extractRemainingPath(String requestPath) {

        PathPattern.PathRemainingMatchInfo matchInfo =
                prefixPattern.matchStartOfPath(
                        PathContainer.parsePath(requestPath)
                );

        if (matchInfo == null) {
            return "";
        }

        return matchInfo.getPathRemaining().value();
    }
}
