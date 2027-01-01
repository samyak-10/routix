package com.routix.analyticsservice.controller;

import com.routix.analyticsservice.document.ApiTrafficRecord;
import com.routix.analyticsservice.dto.TrafficStatistics;
import com.routix.analyticsservice.service.AnalyticsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/traffic")
    public List<ApiTrafficRecord> getTrafficRecords(
            @RequestParam(required = false) String organizationId,
            @RequestParam(required = false) String routeId,
            @RequestParam(required = false) Integer statusCode,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime startTime,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime endTime
    ) {
        return analyticsService.getTrafficRecords(
                organizationId,
                routeId,
                statusCode,
                startTime,
                endTime
        );
    }

    @GetMapping("/statistics")
    public TrafficStatistics getTrafficStatistics(
            @RequestParam(required = false) String organizationId,
            @RequestParam(required = false) String routeId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime startTime,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime endTime
    ) {
        return analyticsService.getTrafficStatistics(
                organizationId,
                routeId,
                startTime,
                endTime
        );
    }
}