package com.routix.apimanagement.exception;

public class HeaderRuleNotFoundException extends RuntimeException {

    public HeaderRuleNotFoundException(Long id) {
        super("Header rule not found: " + id);
    }
}