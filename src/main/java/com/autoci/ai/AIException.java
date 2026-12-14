package com.autoci.ai;

/** Base class for AI problems, so callers can fall back to non-AI behaviour with one catch. */
public class AIException extends RuntimeException {

    public AIException(String message, Throwable cause) {
        super(message, cause);
    }
}
