package com.medha.serviceregistrydemo.orderservice.exception;

/**
 * Raised when product-service cannot be reached at all (e.g. no instance currently
 * registered in Eureka, or a connection failure) as opposed to product-service
 * returning a normal error response.
 */
public class ProductServiceUnavailableException extends RuntimeException {
    public ProductServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
