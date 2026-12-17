package com.splitora.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedAccessException extends SplitoraException {
    public UnauthorizedAccessException(String message) {
        super(message, HttpStatus.FORBIDDEN, "FORBIDDEN");
    }
}
