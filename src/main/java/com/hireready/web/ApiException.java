package com.hireready.web;

import org.springframework.http.HttpStatus;

/** Error that is rendered as {"detail": "..."} - the shape the frontend expects. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;

    public ApiException(HttpStatus status, String detail) {
        super(detail);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
