package com.routix.apimanagement.repository;

import com.routix.apimanagement.entity.ManagementUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ManagementUserRepository
        extends JpaRepository<ManagementUser, Long> {

    Optional<ManagementUser> findByUsername(String username);

    boolean existsByUsername(String username);
}