package com.splitora.exception;

import org.springframework.http.HttpStatus;

public class InvalidFinancialOperationException extends SplitoraException {
    public InvalidFinancialOperationException(String message) {
        super(message, HttpStatus.BAD_REQUEST, "INVALID_FINANCIAL_OPERATION");
    }
}
