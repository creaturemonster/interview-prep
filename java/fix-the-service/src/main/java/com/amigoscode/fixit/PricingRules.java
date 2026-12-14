package com.amigoscode.fixit;

import java.util.List;
import java.util.Objects;

/**
 * Every pricing number that used to be a magic literal inside the fee method, named and
 * held as data. Inject a different instance for a new city or a pricing experiment
 * instead of editing the service (open/closed).
 */
public record PricingRules(
        Money baseFee,
        double includedDistanceKm,
        Money extraKmFee,
        double maxDistanceKm,
        Money smallOrderThreshold,
        Money smallOrderFee,
        Money freeDeliveryThreshold,
        Money peakSurcharge,
        List<TimeWindow> peakWindows) {

    public PricingRules {
        Objects.requireNonNull(baseFee, "baseFee");
        Objects.requireNonNull(extraKmFee, "extraKmFee");
        Objects.requireNonNull(smallOrderThreshold, "smallOrderThreshold");
        Objects.requireNonNull(smallOrderFee, "smallOrderFee");
        Objects.requireNonNull(freeDeliveryThreshold, "freeDeliveryThreshold");
        Objects.requireNonNull(peakSurcharge, "peakSurcharge");
        peakWindows = List.copyOf(Objects.requireNonNull(peakWindows, "peakWindows"));
        if (includedDistanceKm < 0 || maxDistanceKm <= includedDistanceKm) {
            throw new IllegalArgumentException(
                    "need 0 <= includedDistanceKm < maxDistanceKm, got " + includedDistanceKm + " and " + maxDistanceKm);
        }
    }

    /** The rules agreed with the product team, as encoded by the tests. */
    public static final PricingRules STANDARD = new PricingRules(
            Money.ofCents(249),
            3.0,
            Money.ofCents(50),
            15.0,
            Money.ofCents(1_000),
            Money.ofCents(100),
            Money.ofCents(3_000),
            Money.ofCents(100),
            List.of(TimeWindow.of(12, 14), TimeWindow.of(19, 21)));
}
