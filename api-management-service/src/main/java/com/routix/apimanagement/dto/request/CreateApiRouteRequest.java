package com.routix.apimanagement.dto.request;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.util.Set;

@Getter
@Setter
public class CreateApiRouteRequest {

    @NotBlank
    @Size(max = 100)
    private String routeId;

    @NotBlank
    @Size(max = 150)
    private String name;

    @NotBlank
    @Size(max = 500)
    private String pathPattern;

    @NotBlank
    @Size(max = 500)
    private String targetBaseUrl;

    @Size(max = 500)
    private String targetPathPrefix;

    @NotEmpty
    private Set<String> allowedMethods;

    @NotNull
    @Positive
    private Integer requestsPerMinute;

    @NotNull
    @Positive
    private Integer responseTimeoutMs;

    private boolean idempotencyEnabled;
}