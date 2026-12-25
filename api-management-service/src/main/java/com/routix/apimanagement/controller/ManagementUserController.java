package com.routix.apimanagement.controller;

import com.routix.apimanagement.dto.response.ManagementUserResponse;
import com.routix.apimanagement.service.ManagementUserService;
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


    @GetMapping("/{id}")
    public ManagementUserResponse getUserById(@PathVariable Long id) {
        return managementUserService.getUserById(id);
    }

    @GetMapping
    public List<ManagementUserResponse> getAllUsers() {
        return managementUserService.getAllUsers();
    }


}