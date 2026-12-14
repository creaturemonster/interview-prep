package com.amigoscode.shortener;

import java.util.Objects;
import java.util.Random;

/**
 * Random strategy: every code is {@code length} characters drawn uniformly
 * from the same 62-character alphabet as the counter strategy. Codes are
 * unguessable but can collide; {@link UrlShortener} detects a collision
 * and asks for another code instead of overwriting an existing mapping.
 */
public final class RandomCodeGenerator implements CodeGenerator {

    static final int DEFAULT_LENGTH = 8;

    private final Random random;
    private final int length;

    public RandomCodeGenerator() {
        this(new Random(), DEFAULT_LENGTH);
    }

    public RandomCodeGenerator(Random random, int length) {
        if (length < 1) {
            throw new IllegalArgumentException("length must be at least 1: " + length);
        }
        this.random = Objects.requireNonNull(random, "random must not be null");
        this.length = length;
    }

    @Override
    public String next() {
        StringBuilder out = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            out.append(Base62CounterGenerator.ALPHABET.charAt(
                    random.nextInt(Base62CounterGenerator.BASE)));
        }
        return out.toString();
    }
}
