package com.routix.apimanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateRouteHeaderRuleRequest {

    @NotBlank
    @Size(max = 20)
    private String direction;

    @NotBlank
    @Size(max = 30)
    private String action;

    @NotBlank
    @Size(max = 150)
    private String headerName;

    @Size(max = 1000)
    private String headerValue;
}