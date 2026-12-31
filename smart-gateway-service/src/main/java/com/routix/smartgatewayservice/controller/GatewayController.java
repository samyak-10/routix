
package com.routix.smartgatewayservice.controller;

import com.routix.smartgatewayservice.dto.model.CompiledRoute;
import com.routix.smartgatewayservice.dto.model.GatewayRoute;
import com.routix.smartgatewayservice.service.GatewayRequestForwarder;
import com.routix.smartgatewayservice.service.GatewayRequestHandler;
import com.routix.smartgatewayservice.service.HeaderProcessor;
import com.routix.smartgatewayservice.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class GatewayController {

    private final GatewayRequestHandler requestHandler;
    private final GatewayRequestForwarder requestForwarder;
    private final HeaderProcessor headerProcessor;
    private final RateLimitService rateLimitService;

    public GatewayController(
            GatewayRequestHandler requestHandler,
            GatewayRequestForwarder requestForwarder,
            HeaderProcessor headerProcessor,
            RateLimitService rateLimitService
    ) {
        this.requestHandler = requestHandler;
        this.requestForwarder = requestForwarder;
        this.headerProcessor = headerProcessor;
        this.rateLimitService = rateLimitService;
    }

    @RequestMapping("/**")
    public ResponseEntity<byte[]> handleRequest(
            HttpServletRequest request,
            @RequestHeader HttpHeaders headers,
            @RequestBody(required = false) byte[] body
    ) {

        String requestPath = request.getRequestURI();

        if (requestPath.length() > 1 && requestPath.endsWith("/")) {
            requestPath = requestPath.substring(0, requestPath.length() - 1);
        }

        String requestMethod = request.getMethod();

        CompiledRoute compiledRoute =
                requestHandler.findRoute(requestPath, requestMethod);

        // Apply Redis-based rate limiting
        GatewayRoute route = compiledRoute.getRoute();

        String clientIp = request.getRemoteAddr();

        if (!rateLimitService.isAllowed(route, clientIp)) {
            return ResponseEntity
                    .status(HttpStatus.TOO_MANY_REQUESTS)
                    .build();
        }

        String remainingPath =
                compiledRoute.extractRemainingPath(requestPath);

        String targetBaseUrl =
                compiledRoute.getRoute().getTargetBaseUrl();

        String targetPathPrefix =
                compiledRoute.getRoute().getTargetPathPrefix();

        String targetUrl = targetBaseUrl.replaceAll("/+$", "")
                + "/"
                + (targetPathPrefix == null
                ? ""
                : targetPathPrefix.replaceAll("^/+|/+$", ""))
                + (remainingPath.isEmpty()
                ? ""
                : "/" + remainingPath.replaceAll("^/+", ""));

        String queryString = request.getQueryString();

        if (queryString != null) {
            targetUrl += "?" + queryString;
        }

        HttpHeaders processedHeaders = headerProcessor.processRequestHeaders(
                headers,
                compiledRoute.getRoute().getHeaderRules()
        );

        HttpHeaders filteredHeaders =
                headerProcessor.filterRequestHeaders(processedHeaders);

        try {

            ResponseEntity<byte[]> downstreamResponse =
                    requestForwarder.forwardRequest(
                            HttpMethod.valueOf(requestMethod),
                            targetUrl,
                            filteredHeaders,
                            body,
                            compiledRoute.getRoute().getResponseTimeoutMs()
                    );

            HttpHeaders processedResponseHeaders =
                    headerProcessor.processResponseHeaders(
                            downstreamResponse.getHeaders(),
                            compiledRoute.getRoute().getHeaderRules()
                    );

            HttpHeaders filteredResponseHeaders =
                    headerProcessor.filterResponseHeaders(processedResponseHeaders);

            return ResponseEntity
                    .status(downstreamResponse.getStatusCode())
                    .headers(filteredResponseHeaders)
                    .body(downstreamResponse.getBody());

        } catch (ResourceAccessException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to connect to the target server"
            );
        }
    }
}
