package com.autoci.ai;

/** The provider answered, but not with the JSON we asked for. */
public class AIResponseException extends AIException {

    public AIResponseException(String message) {
        super(message, null);
    }

    public AIResponseException(String message, Throwable cause) {
        super(message, cause);
    }
}
