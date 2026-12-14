package com.autoci.github;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * GitHub settings, read from {@code autoci.github.*} (which read environment variables).
 *
 * @param apiUrl GitHub's REST API, https://api.github.com unless you use GitHub Enterprise
 * @param token  personal access token; blank = anonymous, read-only access to public repositories
 */
@ConfigurationProperties(prefix = "autoci.github")
public record GitHubProperties(String apiUrl, String token) {

    public boolean hasToken() {
        return token != null && !token.isBlank();
    }

    /** Never prints the token. */
    @Override
    public String toString() {
        return "GitHubProperties[apiUrl=" + apiUrl + ", token=" + (hasToken() ? "****" : "none") + "]";
    }
}
