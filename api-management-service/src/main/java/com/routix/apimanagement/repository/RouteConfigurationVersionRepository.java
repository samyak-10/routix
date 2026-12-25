package com.routix.apimanagement.repository;

import com.routix.apimanagement.entity.RouteConfigurationVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RouteConfigurationVersionRepository
        extends JpaRepository<RouteConfigurationVersion, Long> {

    List<RouteConfigurationVersion>
    findByApiRoute_IdOrderByVersionNumberDesc(Long routeId);
}