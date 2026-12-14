package com.amigoscode.interview.common;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/** Task 14: the default limit is 100 requests per minute per client; the 101st is a 429. */
class RateLimitFilterTest {

    private static MockHttpServletRequest requestFor(String clientId) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/books");
        if (clientId != null) {
            request.addHeader("X-Client-Id", clientId);
        }
        return request;
    }

    @Test
    void allows100RequestsThenReturns429() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(100, 60);
        AtomicInteger chained = new AtomicInteger();
        FilterChain chain = (req, res) -> chained.incrementAndGet();

        for (int i = 0; i < 100; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(requestFor("client-a"), response, chain);
            assertThat(response.getStatus()).isEqualTo(200);
        }
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(requestFor("client-a"), blocked, chain);

        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getContentAsString()).contains("\"status\":429");
        assertThat(chained.get()).isEqualTo(100);
    }

    @Test
    void limitsArePerClient() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(2, 60);
        FilterChain chain = (req, res) -> {
        };
        for (int i = 0; i < 2; i++) {
            filter.doFilter(requestFor("client-a"), new MockHttpServletResponse(), chain);
        }
        MockHttpServletResponse other = new MockHttpServletResponse();
        filter.doFilter(requestFor("client-b"), other, chain);
        assertThat(other.getStatus()).isEqualTo(200);
    }

    @Test
    void windowSlidesAndAllowsAgain() throws Exception {
        AtomicLong now = new AtomicLong(1_000_000L);
        RateLimitFilter filter = new RateLimitFilter(1, 60_000L, now::get);
        FilterChain chain = (req, res) -> {
        };
        filter.doFilter(requestFor("client-a"), new MockHttpServletResponse(), chain);
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(requestFor("client-a"), blocked, chain);
        assertThat(blocked.getStatus()).isEqualTo(429);

        now.addAndGet(61_000L);
        MockHttpServletResponse after = new MockHttpServletResponse();
        filter.doFilter(requestFor("client-a"), after, chain);
        assertThat(after.getStatus()).isEqualTo(200);
    }

    @Test
    void requestsWithoutAClientIdAreNotCounted() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(1, 60);
        FilterChain chain = (req, res) -> {
        };
        for (int i = 0; i < 5; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(requestFor(null), response, chain);
            assertThat(response.getStatus()).isEqualTo(200);
        }
    }
}
