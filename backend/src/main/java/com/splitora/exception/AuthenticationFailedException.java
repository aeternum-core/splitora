package com.splitora.exception;

import org.springframework.http.HttpStatus;

public class AuthenticationFailedException extends SplitoraException {
    public AuthenticationFailedException(String message) {
        super(message, HttpStatus.UNAUTHORIZED, "AUTHENTICATION_FAILED");
    }
}
