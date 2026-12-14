package com.amigoscode.shortener;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Counter-based strategy: codes are the base62 encoding of an ever
 * increasing counter, so they are unique by construction on one machine.
 * The alphabet is digits, then lower-case, then upper-case letters, which
 * makes the encoding read like an odometer: 0, ..., 9, a, ..., z, A, ...,
 * Z, 10, 11, ...
 */
public final class Base62CounterGenerator implements CodeGenerator {

    static final String ALPHABET =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    static final int BASE = ALPHABET.length(); // 62

    private final AtomicLong counter;

    public Base62CounterGenerator() {
        this(0);
    }

    public Base62CounterGenerator(long start) {
        if (start < 0) {
            throw new IllegalArgumentException("start must not be negative: " + start);
        }
        this.counter = new AtomicLong(start);
    }

    @Override
    public String next() {
        return encode(counter.getAndIncrement());
    }

    /**
     * Encodes a non-negative value in base62, most significant digit
     * first. {@code encode(0)} is {@code "0"}; there are no leading zeros.
     */
    static String encode(long value) {
        if (value < 0) {
            throw new IllegalArgumentException("value must not be negative: " + value);
        }
        if (value == 0) {
            return "0";
        }
        StringBuilder out = new StringBuilder();
        long remaining = value;
        while (remaining > 0) {
            out.append(ALPHABET.charAt((int) (remaining % BASE)));
            remaining /= BASE;
        }
        return out.reverse().toString();
    }
}
