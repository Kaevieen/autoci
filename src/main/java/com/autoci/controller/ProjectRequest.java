package com.autoci.controller;

/**
 * Request body naming a project: either a folder on the machine running AutoCI
 * ({@code projectPath}) or a GitHub repository such as "owner/name" ({@code repository}).
 */
public record ProjectRequest(String projectPath, String repository) {
}
