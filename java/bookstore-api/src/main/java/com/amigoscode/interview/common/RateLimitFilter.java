package com.amigoscode.interview.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Task 14 (rate limiting option): per-client sliding-window limit, 100 requests per minute by
 * default. A client is identified by the X-Client-Id header (in production a gateway / API-key
 * layer supplies a stable client identity). Requests without a client identity are not counted
 * here; anonymous traffic is limited at the edge/gateway — see the README trade-off note.
 * State is in-memory and per node: a distributed deployment needs a shared store (e.g. Redis).
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final int maxRequests;
    private final long windowMillis;
    private final LongSupplier clock;
    private final ConcurrentHashMap<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    @Autowired
    public RateLimitFilter(@Value("${app.rate-limit.max-requests:100}") int maxRequests,
                           @Value("${app.rate-limit.window-seconds:60}") long windowSeconds) {
        this(maxRequests, windowSeconds * 1000L, System::currentTimeMillis);
    }

    RateLimitFilter(int maxRequests, long windowMillis, LongSupplier clock) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String clientId = request.getHeader("X-Client-Id");
        if (clientId == null || clientId.isBlank()) {
            chain.doFilter(request, response);
            return;
        }
        long now = clock.getAsLong();
        Deque<Long> hits = windows.computeIfAbsent(clientId, key -> new ArrayDeque<>());
        boolean allowed;
        synchronized (hits) {
            while (!hits.isEmpty() && hits.peekFirst() <= now - windowMillis) {
                hits.pollFirst();
            }
            allowed = hits.size() < maxRequests;
            if (allowed) {
                hits.addLast(now);
            }
        }
        if (!allowed) {
            response.setStatus(429);
            response.setContentType("application/json");
            // Same shape as ErrorResponse, written by hand so the filter needs no mapper setup.
            String path = request.getRequestURI().replace("\\", "\\\\").replace("\"", "\\\"");
            response.getWriter().write("{\"timestamp\":\"" + java.time.LocalDateTime.now()
                    + "\",\"status\":429,\"message\":\"Too many requests, please try again later\",\"path\":\""
                    + path + "\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
