package com.routix.apimanagement.repository;

import com.routix.apimanagement.entity.RouteHeaderRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RouteHeaderRuleRepository
        extends JpaRepository<RouteHeaderRule, Long> {

    List<RouteHeaderRule> findByApiRoute_Id(Long routeId);

    Optional<RouteHeaderRule> findByIdAndApiRoute_Id(
            Long id, Long routeId
    );
}