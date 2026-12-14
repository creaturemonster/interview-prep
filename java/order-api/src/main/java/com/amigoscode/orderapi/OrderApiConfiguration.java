package com.amigoscode.orderapi;

import com.amigoscode.orderapi.ratelimit.RateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

import java.time.Clock;

@Configuration
public class OrderApiConfiguration {

    /** Inject this wherever you need "now", so tests can control time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Story 3: a fraction where a whole number is expected ({@code "quantity": 1.5},
     * {@code "priceCents": 9.99}) is a 400, never silently truncated to an integer.
     */
    @Bean
    JsonMapperBuilderCustomizer rejectFractionalIntegers() {
        return builder -> builder.withCoercionConfig(LogicalType.Integer,
                config -> config.setCoercion(CoercionInputShape.Float, CoercionAction.Fail));
    }

    /** Story 5: the per-customer token bucket for POST /orders, driven by the same Clock bean. */
    @Bean
    RateLimiter rateLimiter(@Value("${orders.rate-limit.capacity}") int capacity,
                            @Value("${orders.rate-limit.refill-per-second}") double refillPerSecond,
                            Clock clock) {
        return new RateLimiter(capacity, refillPerSecond, clock);
    }
}
