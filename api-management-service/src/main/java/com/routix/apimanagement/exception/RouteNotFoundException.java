package com.routix.apimanagement.exception;

public class RouteNotFoundException extends RuntimeException {

    public RouteNotFoundException(String routeId) {
        super("Route not found: " + routeId);
    }
}