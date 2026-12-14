package com.amigoscode.ds;

/** Task 1. Multiply without the multiplication operator; overflow throws ArithmeticException. */
public final class Multiplier {
    private Multiplier() {}
    public static int multiply(int x, int y) {
        if (x == 0 || y == 0) return 0;
        boolean negative = (x < 0) != (y < 0);
        long a = Math.abs((long) x);
        long b = Math.abs((long) y);
        long result = 0;
        while (b != 0) {
            if ((b & 1L) != 0) result += a;
            a <<= 1;
            b >>= 1;
        }
        long limit = negative ? 2147483648L : 2147483647L;
        if (result > limit) throw new ArithmeticException("integer overflow");
        return negative ? (int) -result : (int) result;
    }
}
