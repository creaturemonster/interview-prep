package com.amigoscode.fixit;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Looks a voucher up by its normalized (trimmed, upper-case) code. Behind an interface
 * so the catalog can become a database or a promotions service without touching the
 * fee logic (dependency inversion). A missing code is an {@link Optional#empty()},
 * never a {@code NullPointerException} to be caught and swallowed.
 */
public interface VoucherCatalog {

    Optional<Voucher> find(String normalizedCode);

    /** The catalog agreed with the product team: FREEDEL, SAVE15, EURO1. */
    static VoucherCatalog standard() {
        return new MapVoucherCatalog(Map.of(
                "FREEDEL", new Voucher.FreeDelivery(),
                "SAVE15", new Voucher.PercentOff(15),
                "EURO1", new Voucher.AmountOff(Money.ofCents(100))));
    }

    record MapVoucherCatalog(Map<String, Voucher> vouchersByCode) implements VoucherCatalog {
        public MapVoucherCatalog {
            vouchersByCode = Map.copyOf(Objects.requireNonNull(vouchersByCode, "vouchersByCode"));
        }

        @Override
        public Optional<Voucher> find(String normalizedCode) {
            return Optional.ofNullable(vouchersByCode.get(normalizedCode));
        }
    }
}
