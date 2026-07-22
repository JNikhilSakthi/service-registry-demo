package com.medha.serviceregistrydemo.orderservice.exception;

/**
 * Raised for state-transition violations, e.g. attempting to cancel an order that is
 * already cancelled.
 */
public class InvalidOrderStateException extends RuntimeException {
    public InvalidOrderStateException(String message) {
        super(message);
    }
}
