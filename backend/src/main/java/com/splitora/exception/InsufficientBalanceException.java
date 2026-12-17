package com.splitora.exception;

import org.springframework.http.HttpStatus;

public class InsufficientBalanceException extends SplitoraException {
    public InsufficientBalanceException(String message) {
        super(message, HttpStatus.BAD_REQUEST, "INSUFFICIENT_BALANCE");
    }
}
