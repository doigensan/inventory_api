package com.tmobile.inventory.exception;

/**
 * Sealed root of all domain-level error signals so the global handler can
 * pattern-match against an exhaustive set.
 */
public sealed abstract class DomainException extends RuntimeException
        permits ResourceNotFoundException, DuplicateResourceException, InsufficientStockException {

    protected DomainException(String message) {
        super(message);
    }
}
