package com.frauddetector.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateExpenseException extends RuntimeException {

    public DuplicateExpenseException(String message) {
        super(message);
    }

    public DuplicateExpenseException(String message, Throwable cause) {
        super(message, cause);
    }
}
