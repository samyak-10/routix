
package com.routix.smartgatewayservice.client;

import com.routix.smartgatewayservice.dto.model.GatewayRoute;
import com.routix.smartgatewayservice.dto.model.OrganizationResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.List;

@Component
public class ManagementApiClient {

    private final RestClient restClient;

    private final String username;
    private final String password;

    private String accessToken;
    private long tokenExpiryTime;

    public ManagementApiClient(
            RestClient.Builder builder,
            @Value("${routix.ams.base-url}") String baseUrl,
            @Value("${routix.ams.username}") String username,
            @Value("${routix.ams.password}") String password
    ) {

        this.restClient = builder
                .baseUrl(baseUrl)
                .build();

        this.username = username;
        this.password = password;
    }

    private synchronized String getAccessToken() {

        // Reuse token if it is still valid
        if (accessToken != null
                && System.currentTimeMillis() < tokenExpiryTime) {
            return accessToken;
        }

        // Login to AMS and obtain a new token
        LoginTokenResponse response = restClient.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new LoginRequest(username, password))
                .retrieve()
                .body(LoginTokenResponse.class);

        if (response == null || response.accessToken() == null) {
            throw new IllegalStateException(
                    "Failed to obtain access token from AMS"
            );
        }

        accessToken = response.accessToken();

        // Refresh one minute before actual expiry
        tokenExpiryTime = System.currentTimeMillis()
                + (response.expiresIn() - 60000);

        return accessToken;
    }

    public List<OrganizationResponse> getActiveOrganizations() {

        OrganizationResponse[] organizations = restClient.get()
                .uri("/api/organizations")
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + getAccessToken()
                )
                .retrieve()
                .body(OrganizationResponse[].class);

        return organizations == null
                ? List.of()
                : Arrays.asList(organizations);
    }

    public List<GatewayRoute> getActiveRoutes(Long organizationId) {

        GatewayRoute[] routes = restClient.get()
                .uri("/api/organizations/{id}/routes", organizationId)
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + getAccessToken()
                )
                .retrieve()
                .body(GatewayRoute[].class);

        return routes == null
                ? List.of()
                : Arrays.asList(routes);
    }

    private record LoginRequest(String username, String password) {}

    private record LoginTokenResponse(
            String accessToken,
            String tokenType,
            long expiresIn
    ) {}
}
