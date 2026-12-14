package com.amigoscode.fixit;

/**
 * A voucher: a closed set of kinds. A new kind is a new record implementing this sealed
 * interface; the fee logic does not change.
 */
public sealed interface Voucher permits Voucher.FreeDelivery, Voucher.PercentOff, Voucher.AmountOff {

    /** Applies this voucher to {@code fee} and returns the new fee, never below zero. */
    Money apply(Money fee);

    record FreeDelivery() implements Voucher {
        @Override
        public Money apply(Money fee) {
            return Money.ZERO;
        }
    }

    record PercentOff(int percent) implements Voucher {
        public PercentOff {
            if (percent < 0 || percent > 100) {
                throw new IllegalArgumentException("percent off must be between 0 and 100: " + percent);
            }
        }

        @Override
        public Money apply(Money fee) {
            return fee.percentOff(percent);
        }
    }

    record AmountOff(Money amount) implements Voucher {
        public AmountOff {
            if (amount == null || amount.isNegative()) {
                throw new IllegalArgumentException("amount off must not be negative: " + amount);
            }
        }

        @Override
        public Money apply(Money fee) {
            return fee.minusFloorAtZero(amount);
        }
    }
}
