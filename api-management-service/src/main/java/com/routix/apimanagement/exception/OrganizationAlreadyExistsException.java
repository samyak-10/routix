package com.routix.apimanagement.exception;

public class OrganizationAlreadyExistsException
        extends RuntimeException {

    public OrganizationAlreadyExistsException(String message) {
        super(message);
    }
}