package com.autoci.generator;

/** Thrown when a template is missing or cannot be filled in. */
public class TemplateRenderException extends RuntimeException {

    public TemplateRenderException(String message, Throwable cause) {
        super(message, cause);
    }
}
