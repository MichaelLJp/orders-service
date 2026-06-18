package com.relatos.orders_service.exception;

import org.springframework.http.HttpStatus;

public class OrderBusinessException extends RuntimeException {

    private final HttpStatus status;

    public OrderBusinessException(String message) {
        this(message, HttpStatus.BAD_REQUEST);
    }

    public OrderBusinessException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
