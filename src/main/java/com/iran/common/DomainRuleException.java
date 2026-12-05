package com.iran.common;

/**
 * Thrown when a request is well-formed but breaks a family rule,
 * e.g. "a person cannot be their own ancestor". Mapped to HTTP 422.
 */
public class DomainRuleException extends RuntimeException {
    public DomainRuleException(String message) {
        super(message);
    }
}
