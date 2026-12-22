package com.assessment.exception;

public class ExecutionServiceException extends RuntimeException {
    public ExecutionServiceException(String message) {
        super(message);
    }

    public ExecutionServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
