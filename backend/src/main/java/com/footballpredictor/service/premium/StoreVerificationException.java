package com.footballpredictor.service.premium;

/** The store could not be reached or rejected the data. */
public class StoreVerificationException extends RuntimeException {
    private final boolean notFound;

    public StoreVerificationException(String message, boolean notFound, Throwable cause) {
        super(message, cause);
        this.notFound = notFound;
    }

    public boolean isNotFound() {
        return notFound;
    }
}
