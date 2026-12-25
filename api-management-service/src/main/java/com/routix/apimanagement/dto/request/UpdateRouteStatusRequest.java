package com.routix.apimanagement.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateRouteStatusRequest {

    @NotNull
    private Boolean active;
}