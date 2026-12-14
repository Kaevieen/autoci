package com.autoci.security;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lets only AutoCI's own page use the API. Binding to 127.0.0.1 is not enough:
 * <ul>
 * <li><b>DNS rebinding</b>: a website can point its own domain at 127.0.0.1, so its scripts
 *     count as "same origin". They still send their own name in the Host header, so
 *     unknown hosts are refused.</li>
 * <li><b>Cross-site requests</b>: another site (or another local app on another port)
 *     could send requests with the user's GitHub token behind them. Browsers say where a
 *     request comes from (Origin, Sec-Fetch-Site), so foreign ones are refused.</li>
 * <li><b>Huge bodies</b> are refused before they are read.</li>
 * </ul>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@EnableConfigurationProperties(AccessProperties.class)
public class RequestGuardFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestGuardFilter.class);
    private static final Set<String> BODY_METHODS = Set.of("POST", "PUT", "PATCH");

    private final AccessProperties properties;

    public RequestGuardFilter(AccessProperties properties) {
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String problem = check(request);
        if (problem != null) {
            log.warn("Refused {} {}: {}", request.getMethod(), request.getRequestURI(), problem);
            HttpStatus status = problem.startsWith("Request body") ? HttpStatus.CONTENT_TOO_LARGE
                    : problem.startsWith("Missing") ? HttpStatus.LENGTH_REQUIRED : HttpStatus.FORBIDDEN;
            response.setStatus(status.value());
            response.setContentType("application/problem+json");
            response.getWriter().write("{\"title\":\"" + status.getReasonPhrase() + "\",\"status\":" + status.value()
                    + ",\"detail\":\"" + problem + "\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    /** Returns why the request is refused, or null if it may pass. Messages contain no request data. */
    String check(HttpServletRequest request) {
        String host = hostHeader(request);
        if (!properties.allowedHosts().contains(hostName(host))) {
            return "Unknown host name: add it to ALLOWED_HOSTS if you trust it";
        }
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if (fetchSite != null && !fetchSite.equals("same-origin") && !fetchSite.equals("none")) {
            return "Cross-site requests are not allowed";
        }
        String origin = request.getHeader("Origin");
        if (origin != null && !sameOrigin(origin, host)) {
            return "Cross-site requests are not allowed";
        }
        if (BODY_METHODS.contains(request.getMethod())) {
            long length = request.getContentLengthLong();
            if (length < 0) {
                return "Missing Content-Length";
            }
            if (length > properties.maxRequestBytes()) {
                return "Request body is too large";
            }
        }
        return null;
    }

    /** HTTP/1.1 clients always send Host (Tomcat refuses requests without it); fall back for others. */
    private static String hostHeader(HttpServletRequest request) {
        String host = request.getHeader("Host");
        if (host != null) {
            return host;
        }
        int port = request.getServerPort();
        return request.getServerName() + (port == 80 || port == 443 || port <= 0 ? "" : ":" + port);
    }

    /** "localhost:8080" -> "localhost", "[::1]:8080" -> "[::1]". */
    static String hostName(String hostHeader) {
        String value = hostHeader.strip().toLowerCase(Locale.ROOT);
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            return end < 0 ? value : value.substring(0, end + 1);
        }
        int colon = value.indexOf(':');
        return colon < 0 ? value : value.substring(0, colon);
    }

    /** The page's origin must be exactly the address the request was sent to (host and port). */
    static boolean sameOrigin(String origin, String hostHeader) {
        try {
            URI uri = URI.create(origin.strip());
            String authority = uri.getRawAuthority();
            return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    && authority != null && authority.equalsIgnoreCase(hostHeader.strip());
        } catch (IllegalArgumentException e) {
            return false; // includes Origin: null (sandboxed frames, local files)
        }
    }
}
