
package com.routix.smartgatewayservice.event;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ApiTrafficEvent {

    private String organizationId;
    private String routeId;
    private String path;
    private String httpMethod;
    private int statusCode;
    private long responseTimeMs;
    private LocalDateTime timestamp;
}
