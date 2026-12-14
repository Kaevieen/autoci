package com.autoci.ai;

/** AI is turned off, or the provider could not be reached or refused the request. */
public class AIUnavailableException extends AIException {

    public AIUnavailableException(String message) {
        super(message, null);
    }

    public AIUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
