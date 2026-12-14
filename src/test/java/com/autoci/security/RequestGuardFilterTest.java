package com.autoci.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class RequestGuardFilterTest {

    private final RequestGuardFilter filter =
            new RequestGuardFilter(new AccessProperties(List.of("localhost", "127.0.0.1"), 100));

    private static MockHttpServletRequest request(String method, String host) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/ci/validate");
        request.addHeader("Host", host);
        return request;
    }

    @Test
    void localRequestPasses() {
        MockHttpServletRequest request = request("POST", "localhost:8080");
        request.addHeader("Origin", "http://localhost:8080");
        request.addHeader("Sec-Fetch-Site", "same-origin");
        request.setContent("{}".getBytes());

        assertThat(filter.check(request)).isNull();
    }

    @Test
    void dnsRebindingIsRefused() {
        // evil.example resolves to 127.0.0.1, but the browser still sends its name.
        assertThat(filter.check(request("GET", "evil.example:8080"))).contains("Unknown host");
    }

    @Test
    void otherOriginsAreRefused() {
        for (String origin : List.of("https://evil.example", "http://localhost:3000", "null", "http://localhost:8080.evil.example")) {
            MockHttpServletRequest request = request("POST", "localhost:8080");
            request.addHeader("Origin", origin);
            request.setContent("{}".getBytes());

            assertThat(filter.check(request)).as(origin).contains("Cross-site");
        }
    }

    @Test
    void crossSiteFetchIsRefusedEvenWithoutOrigin() {
        MockHttpServletRequest request = request("GET", "localhost:8080");
        request.addHeader("Sec-Fetch-Site", "cross-site");

        assertThat(filter.check(request)).contains("Cross-site");
    }

    @Test
    void typingTheAddressInTheBrowserPasses() {
        MockHttpServletRequest request = request("GET", "127.0.0.1:8080");
        request.addHeader("Sec-Fetch-Site", "none");

        assertThat(filter.check(request)).isNull();
    }

    @Test
    void bodiesMustHaveAKnownLimitedSize() {
        MockHttpServletRequest tooLarge = request("POST", "localhost");
        tooLarge.setContent(new byte[101]);
        MockHttpServletRequest unknownSize = request("POST", "localhost");

        assertThat(filter.check(tooLarge)).contains("too large");
        assertThat(filter.check(unknownSize)).contains("Missing Content-Length");
    }

    @Test
    void readsHostNamesWithPortsAndIpv6() {
        assertThat(RequestGuardFilter.hostName("LocalHost:8080")).isEqualTo("localhost");
        assertThat(RequestGuardFilter.hostName("[::1]:8080")).isEqualTo("[::1]");
        assertThat(RequestGuardFilter.hostName("127.0.0.1")).isEqualTo("127.0.0.1");
    }
}
