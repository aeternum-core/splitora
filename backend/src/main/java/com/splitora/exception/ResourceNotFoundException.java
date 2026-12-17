package com.splitora.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends SplitoraException {
    public ResourceNotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
    }
}
