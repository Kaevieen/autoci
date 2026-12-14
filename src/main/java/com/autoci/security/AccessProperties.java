package com.autoci.security;

import java.util.List;
import java.util.Locale;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Who may talk to AutoCI's API.
 *
 * @param allowedHosts    host names the browser may use to reach AutoCI (the Host header,
 *                        without port); anything else is refused, which blocks DNS rebinding
 * @param maxRequestBytes larger request bodies are refused before they are read
 */
@ConfigurationProperties("autoci.security")
public record AccessProperties(List<String> allowedHosts, long maxRequestBytes) {

    public AccessProperties {
        allowedHosts = allowedHosts == null || allowedHosts.isEmpty()
                ? List.of("localhost", "127.0.0.1", "[::1]")
                : allowedHosts.stream().map(h -> h.strip().toLowerCase(Locale.ROOT)).filter(h -> !h.isEmpty()).toList();
        maxRequestBytes = maxRequestBytes > 0 ? maxRequestBytes : 8_000_000;
    }
}
