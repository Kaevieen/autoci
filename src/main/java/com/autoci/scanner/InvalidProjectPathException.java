package com.autoci.scanner;

/** Thrown when the path given to the scanner is not a readable directory. */
public class InvalidProjectPathException extends RuntimeException {

    public InvalidProjectPathException(String message) {
        super(message);
    }
}
