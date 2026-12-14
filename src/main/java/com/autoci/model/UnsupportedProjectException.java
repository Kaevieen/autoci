package com.autoci.model;

/** Thrown when AutoCI has no CI support for the detected kind of project. */
public class UnsupportedProjectException extends IllegalArgumentException {

    public UnsupportedProjectException(String message) {
        super(message);
    }
}
