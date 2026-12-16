package com.eventmanagement.system.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class PasswordResetAttemptException extends RuntimeException {
    public PasswordResetAttemptException(String message) { super(message); }
}
