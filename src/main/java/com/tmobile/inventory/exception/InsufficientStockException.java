package com.tmobile.inventory.exception;

public final class InsufficientStockException extends DomainException {
    public InsufficientStockException(String message) {
        super(message);
    }
}
