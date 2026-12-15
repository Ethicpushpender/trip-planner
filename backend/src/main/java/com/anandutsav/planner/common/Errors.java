package com.anandutsav.planner.common;

/** Application exceptions, mapped to HTTP statuses by ApiExceptionHandler. */
public final class Errors {
    private Errors() {}

    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String what) { super(what + " not found"); }
    }

    public static class BadRequestException extends RuntimeException {
        public BadRequestException(String message) { super(message); }
    }

    /** The AI provider failed, timed out, refused, or returned output that did not pass validation. */
    public static class AiException extends RuntimeException {
        public AiException(String message) { super(message); }
        public AiException(String message, Throwable cause) { super(message, cause); }
    }
}
