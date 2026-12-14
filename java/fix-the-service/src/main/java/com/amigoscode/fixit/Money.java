package com.amigoscode.fixit;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * An amount of money held as whole cents in a {@code long}. Never a {@code double}:
 * binary floating point cannot represent 0.1 exactly, so sums drift and a floor or a
 * cast can silently lose a cent.
 *
 * <p>The single rounding rule for the whole service lives here: {@link #percentOff(int)}
 * (and {@link #ofEuros(double)} for values entering the system) round {@code HALF_UP}
 * to the cent.
 */
public record Money(long cents) implements Comparable<Money> {

    public static final Money ZERO = new Money(0);

    public static Money ofCents(long cents) {
        return new Money(cents);
    }

    /** Converts an amount in euros (e.g. a basket total supplied by a caller) to cents, half up. */
    public static Money ofEuros(double euros) {
        long cents = BigDecimal.valueOf(euros)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
        return new Money(cents);
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(cents, other.cents));
    }

    public Money times(int factor) {
        return new Money(Math.multiplyExact(cents, factor));
    }

    /** Subtracts {@code other}, never going below zero: a discount can never become a refund. */
    public Money minusFloorAtZero(Money other) {
        return new Money(Math.max(0, cents - other.cents));
    }

    /** Returns this amount reduced by {@code percent} percent, rounded half up to the cent. */
    public Money percentOff(int percent) {
        if (percent < 0 || percent > 100) {
            throw new IllegalArgumentException("percent off must be between 0 and 100: " + percent);
        }
        long discounted = BigDecimal.valueOf(cents)
                .multiply(BigDecimal.valueOf(100L - percent))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                .longValueExact();
        return new Money(discounted);
    }

    public boolean isAtLeast(Money other) {
        return cents >= other.cents;
    }

    public boolean isLessThan(Money other) {
        return cents < other.cents;
    }

    public boolean isNegative() {
        return cents < 0;
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(cents, other.cents);
    }

    @Override
    public String toString() {
        return BigDecimal.valueOf(cents).movePointLeft(2).toPlainString();
    }
}
