package com.amigoscode.fixit;

/**
 * One fee calculation request, with meaningful names instead of {@code d}, {@code b}, {@code v}.
 *
 * @param distanceKm  delivery distance in kilometres
 * @param basket      basket total (money, in cents)
 * @param voucherCode voucher code as typed by the customer, or {@code null} for none;
 *                    case and surrounding spaces do not matter
 */
public record DeliveryRequest(double distanceKm, Money basket, String voucherCode) {

    /** Convenience factory for callers that still hold the basket as a double of euros. */
    public static DeliveryRequest ofEuros(double distanceKm, double basketEuros, String voucherCode) {
        return new DeliveryRequest(distanceKm, Money.ofEuros(basketEuros), voucherCode);
    }
}
