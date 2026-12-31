
package com.routix.apimanagement.controller;

import com.routix.apimanagement.dto.request.CreateManagementUserRequest;
import com.routix.apimanagement.dto.response.ManagementUserResponse;
import com.routix.apimanagement.service.ManagementUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/management-users")
public class ManagementUserController {

    private final ManagementUserService managementUserService;

    public ManagementUserController(
            ManagementUserService managementUserService) {
        this.managementUserService = managementUserService;
    }

    @PostMapping
    public ResponseEntity<ManagementUserResponse> createManagementUser(
            @Valid @RequestBody CreateManagementUserRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(managementUserService.createManagementUser(request));
    }

    @GetMapping("/{id}")
    public ManagementUserResponse getUserById(@PathVariable Long id) {
        return managementUserService.getUserById(id);
    }

    @GetMapping
    public List<ManagementUserResponse> getAllUsers() {
        return managementUserService.getAllUsers();
    }
}
