package com.amigoscode.fixit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The original 15 scenarios, with the same inputs and the same expected amounts, adapted
 * mechanically to the Task 2 API (Money in cents, DeliveryRequest, injected Clock),
 * plus new tests on both sides of every fixed boundary, time zones and injected rules.
 */
class DeliveryFeeServiceTest {

    static final LocalTime OFF_PEAK = LocalTime.of(10, 0);
    static final ZoneId ZONE = ZoneOffset.UTC;

    /** Builds a service whose clock is fixed at {@code time} (UTC) and quotes a fee in cents. */
    static Money feeAt(double distanceKm, double basketEuros, String voucherCode, LocalTime time) {
        return serviceAt(time).calculateFee(DeliveryRequest.ofEuros(distanceKm, basketEuros, voucherCode));
    }

    static DeliveryFeeService serviceAt(LocalTime time) {
        Clock clock = Clock.fixed(time.atDate(java.time.LocalDate.of(2026, 1, 5)).toInstant(ZoneOffset.UTC), ZONE);
        return new DeliveryFeeService(clock);
    }

    @Test
    void shortTripPaysTheBaseFee() {
        assertThat(feeAt(2.0, 20.00, null, OFF_PEAK)).isEqualTo(Money.ofCents(249));
    }

    @Test
    void everyStartedKmAfterThreeAddsFiftyCents() {
        assertThat(feeAt(4.2, 20.00, null, OFF_PEAK)).isEqualTo(Money.ofCents(349));
    }

    @Test
    void longestAllowedTripIsAccepted() {
        assertThat(feeAt(15.0, 20.00, null, OFF_PEAK)).isEqualTo(Money.ofCents(849));
    }

    @Test
    void rejectsTripsOutOfRange() {
        assertThatThrownBy(() -> feeAt(0, 20.00, null, OFF_PEAK))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> feeAt(15.1, 20.00, null, OFF_PEAK))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void smallBasketPaysTheSmallOrderFee() {
        assertThat(feeAt(2.0, 8.00, null, OFF_PEAK)).isEqualTo(Money.ofCents(349));
    }

    @Test
    void bigBasketGetsFreeDelivery() {
        assertThat(feeAt(8.0, 45.00, null, OFF_PEAK)).isEqualTo(Money.ZERO);
    }

    @Test
    void basketOfExactlyThirtyGetsFreeDelivery() {
        assertThat(feeAt(2.0, 30.00, null, OFF_PEAK)).isEqualTo(Money.ZERO);
    }

    @Test
    void lunchPeakStartsAtNoon() {
        assertThat(feeAt(2.0, 20.00, null, LocalTime.of(12, 0))).isEqualTo(Money.ofCents(349));
    }

    @Test
    void lunchPeakIsOverAtTwo() {
        assertThat(feeAt(2.0, 20.00, null, LocalTime.of(14, 0))).isEqualTo(Money.ofCents(249));
    }

    @Test
    void dinnerPeakRunsUntilJustBeforeNine() {
        assertThat(feeAt(2.0, 20.00, null, LocalTime.of(20, 59))).isEqualTo(Money.ofCents(349));
    }

    @Test
    void freeDeliveryVoucherMakesItFree() {
        assertThat(feeAt(8.0, 20.00, "FREEDEL", OFF_PEAK)).isEqualTo(Money.ZERO);
    }

    @Test
    void voucherCodesAreCaseInsensitive() {
        assertThat(feeAt(8.0, 20.00, " freedel ", OFF_PEAK)).isEqualTo(Money.ZERO);
    }

    @Test
    void percentageVoucherRoundsHalfUpToTheCent() {
        // 3.49 * 0.85 = 2.9665 -> 2.97
        assertThat(feeAt(5.0, 20.00, "SAVE15", OFF_PEAK)).isEqualTo(Money.ofCents(297));
    }

    @Test
    void euroOffVoucherTakesOneEuroOff() {
        assertThat(feeAt(5.0, 20.00, "EURO1", OFF_PEAK)).isEqualTo(Money.ofCents(249));
    }

    @Test
    void unknownVoucherIsIgnored() {
        assertThat(feeAt(2.0, 20.00, "WHATEVER", OFF_PEAK)).isEqualTo(Money.ofCents(249));
    }

    // --- New tests added in the Task 2 pass ---

    @Test
    void basketJustUnderThirtyStillPays() {
        assertThat(feeAt(2.0, 29.99, null, OFF_PEAK)).isEqualTo(Money.ofCents(249));
    }

    @Test
    void basketOfExactlyTenPaysNoSmallOrderFee() {
        assertThat(feeAt(2.0, 10.00, null, OFF_PEAK)).isEqualTo(Money.ofCents(249));
    }

    @Test
    void exactlyThreeKmPaysNoExtraDistanceFee() {
        assertThat(feeAt(3.0, 20.00, null, OFF_PEAK)).isEqualTo(Money.ofCents(249));
    }

    @Test
    void justBeforeLunchPeakIsOffPeak() {
        assertThat(feeAt(2.0, 20.00, null, LocalTime.of(11, 59))).isEqualTo(Money.ofCents(249));
    }

    @Test
    void dinnerPeakStartsAtSevenAndEndsAtNine() {
        assertThat(feeAt(2.0, 20.00, null, LocalTime.of(19, 0))).isEqualTo(Money.ofCents(349));
        assertThat(feeAt(2.0, 20.00, null, LocalTime.of(21, 0))).isEqualTo(Money.ofCents(249));
    }

    @Test
    void rejectsNaNAndNegativeInputs() {
        assertThatThrownBy(() -> feeAt(Double.NaN, 20.00, null, OFF_PEAK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("distance");
        assertThatThrownBy(() -> feeAt(2.0, -1.00, null, OFF_PEAK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("basket");
    }

    @Test
    void blankVoucherIsTreatedAsNoVoucher() {
        assertThat(feeAt(2.0, 20.00, "   ", OFF_PEAK)).isEqualTo(Money.ofCents(249));
    }

    @Test
    void amountOffVoucherNeverMakesTheFeeNegative() {
        PricingRules cheapRules = new PricingRules(
                Money.ofCents(50), 3.0, Money.ofCents(50), 15.0,
                Money.ofCents(1_000), Money.ofCents(100), Money.ofCents(3_000),
                Money.ofCents(100), List.of());
        Clock clock = Clock.fixed(Instant.parse("2026-01-05T10:00:00Z"), ZONE);
        DeliveryFeeService service = new DeliveryFeeService(cheapRules, VoucherCatalog.standard(), clock);
        assertThat(service.calculateFee(DeliveryRequest.ofEuros(2.0, 20.00, "EURO1"))).isEqualTo(Money.ZERO);
    }

    @Test
    void injectedRulesChangeThePriceWithoutEditingTheService() {
        PricingRules rules = new PricingRules(
                Money.ofCents(300), 3.0, Money.ofCents(50), 15.0,
                Money.ofCents(1_000), Money.ofCents(100), Money.ofCents(3_000),
                Money.ofCents(100), List.of(TimeWindow.of(12, 14), TimeWindow.of(19, 21)));
        Clock clock = Clock.fixed(Instant.parse("2026-01-05T10:00:00Z"), ZONE);
        DeliveryFeeService service = new DeliveryFeeService(rules, VoucherCatalog.standard(), clock);
        assertThat(service.calculateFee(DeliveryRequest.ofEuros(2.0, 20.00, null)))
                .isEqualTo(Money.ofCents(300));
    }

    @Test
    void peakIsEvaluatedInTheClocksZone() {
        // 11:30 UTC is 12:30 in Berlin in January: off-peak in UTC, peak in Berlin.
        Instant instant = Instant.parse("2026-01-05T11:30:00Z");
        DeliveryFeeService utcService = new DeliveryFeeService(Clock.fixed(instant, ZoneOffset.UTC));
        DeliveryFeeService berlinService = new DeliveryFeeService(Clock.fixed(instant, ZoneId.of("Europe/Berlin")));
        DeliveryRequest request = DeliveryRequest.ofEuros(2.0, 20.00, null);
        assertThat(utcService.calculateFee(request)).isEqualTo(Money.ofCents(249));
        assertThat(berlinService.calculateFee(request)).isEqualTo(Money.ofCents(349));
    }
}
