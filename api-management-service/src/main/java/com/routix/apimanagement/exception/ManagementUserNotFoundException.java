package com.routix.apimanagement.exception;

public class ManagementUserNotFoundException extends RuntimeException {

    public ManagementUserNotFoundException(Long id) {
        super("Management user not found: " + id);
    }
}