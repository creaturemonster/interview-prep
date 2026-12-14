package com.amigoscode.fixit;

import java.time.Clock;
import java.time.LocalTime;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Calculates the delivery fee for an order.
 *
 * <p>Pricing rules, as agreed with the product team (the tests encode these; the numbers
 * themselves live in {@link PricingRules#STANDARD}):
 * <ol>
 *   <li>Distance must be more than 0 km and at most the rules' maximum, otherwise the order is rejected.</li>
 *   <li>The base fee covers the first included kilometres. Every started km after that adds the extra-km fee.</li>
 *   <li>Baskets under the small-order threshold pay the small-order fee.</li>
 *   <li>Peak windows add the peak surcharge. Windows are half-open: start included, end excluded.</li>
 *   <li>Baskets at or over the free-delivery threshold get free delivery: the fee is zero.</li>
 *   <li>Voucher codes are case-insensitive. Unknown or missing codes are ignored.
 *     <ul>
 *       <li>{@code FREEDEL}: the fee becomes zero</li>
 *       <li>{@code SAVE15}: 15% off the fee</li>
 *       <li>{@code EURO1}: 1.00 off the fee, never below zero</li>
 *     </ul>
 *   </li>
 *   <li>Money is held in cents; the one rounding rule (half up) lives in {@link Money}.</li>
 * </ol>
 *
 * <p>Time comes from the injected {@link Clock} (peak is evaluated in the clock's zone);
 * there is no {@code LocalTime.now()} and no test-only overload.
 */
public class DeliveryFeeService {

    private static final System.Logger LOGGER = System.getLogger(DeliveryFeeService.class.getName());

    private final PricingRules rules;
    private final VoucherCatalog voucherCatalog;
    private final Clock clock;

    public DeliveryFeeService(PricingRules rules, VoucherCatalog voucherCatalog, Clock clock) {
        this.rules = Objects.requireNonNull(rules, "rules");
        this.voucherCatalog = Objects.requireNonNull(voucherCatalog, "voucherCatalog");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Production wiring: standard rules and catalog, system clock in the default zone. */
    public DeliveryFeeService() {
        this(PricingRules.STANDARD, VoucherCatalog.standard(), Clock.systemDefaultZone());
    }

    public DeliveryFeeService(Clock clock) {
        this(PricingRules.STANDARD, VoucherCatalog.standard(), clock);
    }

    public Money calculateFee(DeliveryRequest request) {
        Objects.requireNonNull(request, "request");
        requireDeliverable(request);
        if (qualifiesForFreeDelivery(request.basket())) {
            LOGGER.log(System.Logger.Level.DEBUG, () -> "free delivery for basket " + request.basket());
            return Money.ZERO;
        }
        Money fee = rules.baseFee()
                .plus(extraDistanceFee(request.distanceKm()))
                .plus(smallOrderFee(request.basket()))
                .plus(peakSurcharge(LocalTime.now(clock)));
        Money finalFee = applyVoucher(fee, request.voucherCode());
        LOGGER.log(System.Logger.Level.DEBUG, () -> "fee " + finalFee + " for " + request);
        return finalFee;
    }

    private void requireDeliverable(DeliveryRequest request) {
        double distanceKm = request.distanceKm();
        if (Double.isNaN(distanceKm) || Double.isInfinite(distanceKm) || distanceKm <= 0) {
            throw new IllegalArgumentException("distance must be more than 0 km, was " + distanceKm);
        }
        if (distanceKm > rules.maxDistanceKm()) {
            throw new IllegalArgumentException(
                    "distance " + distanceKm + " km exceeds the maximum " + rules.maxDistanceKm() + " km");
        }
        if (request.basket() == null) {
            throw new IllegalArgumentException("basket must not be null");
        }
        if (request.basket().isNegative()) {
            throw new IllegalArgumentException("basket must not be negative, was " + request.basket());
        }
    }

    private boolean qualifiesForFreeDelivery(Money basket) {
        return basket.isAtLeast(rules.freeDeliveryThreshold());
    }

    private Money extraDistanceFee(double distanceKm) {
        if (distanceKm <= rules.includedDistanceKm()) {
            return Money.ZERO;
        }
        int startedExtraKm = (int) Math.ceil(distanceKm - rules.includedDistanceKm());
        return rules.extraKmFee().times(startedExtraKm);
    }

    private Money smallOrderFee(Money basket) {
        return basket.isLessThan(rules.smallOrderThreshold()) ? rules.smallOrderFee() : Money.ZERO;
    }

    private Money peakSurcharge(LocalTime time) {
        boolean peak = rules.peakWindows().stream().anyMatch(window -> window.contains(time));
        return peak ? rules.peakSurcharge() : Money.ZERO;
    }

    private Money applyVoucher(Money fee, String voucherCode) {
        if (voucherCode == null || voucherCode.isBlank()) {
            return fee; // no voucher: handled explicitly, not by catching an exception
        }
        String normalizedCode = voucherCode.trim().toUpperCase(Locale.ROOT);
        Optional<Voucher> voucher = voucherCatalog.find(normalizedCode);
        if (voucher.isEmpty()) {
            LOGGER.log(System.Logger.Level.INFO, () -> "unknown voucher code ignored: " + normalizedCode);
            return fee;
        }
        LOGGER.log(System.Logger.Level.DEBUG, () -> "applying voucher " + normalizedCode);
        return voucher.get().apply(fee);
    }
}
