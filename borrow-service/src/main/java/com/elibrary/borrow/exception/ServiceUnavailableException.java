package com.elibrary.borrow.exception;

public class ServiceUnavailableException extends IllegalStateException {

    public ServiceUnavailableException(String message) {
        super(message);
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
