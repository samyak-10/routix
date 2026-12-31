
package com.routix.smartgatewayservice.dto.model;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter

//================== to take RouteHeaderRuleResponse =======================

public class HeaderRoute {

    private Long id;
    private String direction;
    private String action;
    private String headerName;
    private String headerValue;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
