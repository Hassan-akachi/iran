package com.iran.common;

/** The request clashes with existing data, e.g. email already registered. Mapped to HTTP 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
