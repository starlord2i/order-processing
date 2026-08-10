package com.example.orderprocessing.api.exception;

/**
 * Raised when an order fails domain or business-rule validation.
 */
public class InvalidOrderException extends RuntimeException {

    public InvalidOrderException(String message) {
        super(message);
    }
}
