package com.autoci.controller;

/** Request body holding the text of a workflow file to validate. */
public record ValidateRequest(String content) {
}
