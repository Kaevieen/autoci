package com.autoci.controller;

/** Either a pasted {@code log}, or a GitHub {@code repository} and {@code jobId}. */
public record FailureRequest(String log, String repository, Long jobId) {
}
