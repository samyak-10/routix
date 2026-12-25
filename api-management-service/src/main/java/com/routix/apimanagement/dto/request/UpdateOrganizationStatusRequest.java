package com.routix.apimanagement.dto.request;

import com.routix.apimanagement.entity.OrganizationStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateOrganizationStatusRequest {

    @NotNull
    private OrganizationStatus status;
}