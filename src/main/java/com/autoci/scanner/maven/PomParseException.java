package com.autoci.scanner.maven;

/** Thrown when a pom.xml cannot be read or is not valid XML. */
public class PomParseException extends RuntimeException {

    public PomParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
