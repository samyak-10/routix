package com.routix.apimanagement.repository;

import com.routix.apimanagement.entity.ApiRoute;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApiRouteRepository
        extends JpaRepository<ApiRoute, Long> {

    List<ApiRoute> findByOrganization_Id(Long organizationId);

    Optional<ApiRoute> findByOrganization_IdAndRouteId(
            Long organizationId, String routeId);

    boolean existsByOrganization_IdAndRouteId(
            Long organizationId, String routeId);
}