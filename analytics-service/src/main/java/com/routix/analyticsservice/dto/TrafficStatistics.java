package com.routix.analyticsservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TrafficStatistics {

    private long totalRequests;
    private long successfulRequests;
    private long failedRequests;
    private double averageResponseTimeMs;
}