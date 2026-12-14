package com.amigoscode.sqltransfer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransfersTest {

    Database db;
    Transfers transfers;

    @BeforeEach
    void setUp() {
        db = new Database();
        db.createAccount("A", new BigDecimal("100.00"));
        db.createAccount("B", new BigDecimal("50.00"));
        transfers = new Transfers(db);
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void databaseIsWiredUp() {
        assertThat(db.balance("A")).isEqualByComparingTo("100.00");
        assertThat(db.balance("B")).isEqualByComparingTo("50.00");
    }

    @Test
    void naiveTransferMovesMoney() {
        transfers.transferNaive("A", "B", new BigDecimal("30.00"));
        assertThat(db.balance("A")).isEqualByComparingTo("70.00");
        assertThat(db.balance("B")).isEqualByComparingTo("80.00");
    }

    @FunctionalInterface
    interface TransferVariant {
        void transfer(String from, String to, BigDecimal amount);
    }

    List<TransferVariant> variants() {
        return List.of(
                (f, t, a) -> transfers.transferNaive(f, t, a),
                (f, t, a) -> transfers.transferPessimistic(f, t, a),
                (f, t, a) -> transfers.transferOptimistic(f, t, a),
                (f, t, a) -> transfers.transferOneStatement(f, t, a));
    }

    @Nested
    class Naive {
        @Test
        void insufficientFundsLeavesBothSidesUnchanged() {
            assertThatThrownBy(() -> transfers.transferNaive("A", "B", new BigDecimal("100.01")))
                    .isInstanceOf(InsufficientFundsException.class);
            assertThat(db.balance("A")).isEqualByComparingTo("100.00");
            assertThat(db.balance("B")).isEqualByComparingTo("50.00");
        }

        @Test
        void unknownReceiverDoesNotLeaveSenderDebited() {
            assertThatThrownBy(() -> transfers.transferNaive("A", "ZZZ", new BigDecimal("10.00")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("no such account: ZZZ");
            assertThat(db.balance("A")).isEqualByComparingTo("100.00");
        }

        @Test
        void readBalanceRejectsUnknownAccount() throws Exception {
            try (Connection c = db.connect()) {
                assertThatThrownBy(() -> Transfers.readBalance(c, "ZZZ"))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("no such account: ZZZ");
            }
        }
    }

    @Nested
    class Pessimistic {
        @Test
        void movesMoney() {
            transfers.transferPessimistic("A", "B", new BigDecimal("30.00"));
            assertThat(db.balance("A")).isEqualByComparingTo("70.00");
            assertThat(db.balance("B")).isEqualByComparingTo("80.00");
        }

        @Test
        void doesNotChangeVersions() throws Exception {
            transfers.transferPessimistic("A", "B", new BigDecimal("30.00"));
            try (Connection c = db.connect()) {
                assertThat(Transfers.readVersioned(c, "A").version()).isZero();
                assertThat(Transfers.readVersioned(c, "B").version()).isZero();
            }
        }
    }

    @Nested
    class Optimistic {
        @Test
        void movesMoneyAndBumpsBothVersions() throws Exception {
            transfers.transferOptimistic("A", "B", new BigDecimal("30.00"));
            assertThat(db.balance("A")).isEqualByComparingTo("70.00");
            assertThat(db.balance("B")).isEqualByComparingTo("80.00");
            try (Connection c = db.connect()) {
                assertThat(Transfers.readVersioned(c, "A").version()).isEqualTo(1);
                assertThat(Transfers.readVersioned(c, "B").version()).isEqualTo(1);
            }
        }

        @Test
        void budgetOfOneStillWorksWhenUncontended() {
            Transfers oneShot = new Transfers(db, 1);
            oneShot.transferOptimistic("A", "B", new BigDecimal("10.00"));
            assertThat(db.balance("A")).isEqualByComparingTo("90.00");
            assertThat(db.balance("B")).isEqualByComparingTo("60.00");
        }
    }

    @Nested
    class OneStatement {
        @Test
        void movesMoney() {
            transfers.transferOneStatement("A", "B", new BigDecimal("30.00"));
            assertThat(db.balance("A")).isEqualByComparingTo("70.00");
            assertThat(db.balance("B")).isEqualByComparingTo("80.00");
        }

        @Test
        void insufficientIsNotReportedAsUnknownAccount() {
            assertThatThrownBy(() -> transfers.transferOneStatement("A", "B", new BigDecimal("500.00")))
                    .isInstanceOf(InsufficientFundsException.class);
            assertThat(db.balance("A")).isEqualByComparingTo("100.00");
            assertThat(db.balance("B")).isEqualByComparingTo("50.00");
        }
    }

    @Nested
    class EveryVariant {
        @Test
        void sameAccountIsRejected() {
            for (TransferVariant v : variants()) {
                assertThatThrownBy(() -> v.transfer("A", "A", new BigDecimal("10.00")))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("same account");
            }
            assertThat(db.balance("A")).isEqualByComparingTo("100.00");
        }

        @Test
        void zeroAmountIsRejected() {
            for (TransferVariant v : variants()) {
                assertThatThrownBy(() -> v.transfer("A", "B", new BigDecimal("0.00")))
                        .isInstanceOf(IllegalArgumentException.class);
            }
        }

        @Test
        void negativeAmountIsRejected() {
            for (TransferVariant v : variants()) {
                assertThatThrownBy(() -> v.transfer("A", "B", new BigDecimal("-5.00")))
                        .isInstanceOf(IllegalArgumentException.class);
            }
        }

        @Test
        void nullAmountIsRejected() {
            for (TransferVariant v : variants()) {
                assertThatThrownBy(() -> v.transfer("A", "B", null))
                        .isInstanceOf(IllegalArgumentException.class);
            }
        }

        @Test
        void unknownSenderIsRejected() {
            for (TransferVariant v : variants()) {
                assertThatThrownBy(() -> v.transfer("ZZZ", "B", new BigDecimal("10.00")))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("no such account: ZZZ");
            }
            assertThat(db.balance("B")).isEqualByComparingTo("50.00");
        }

        @Test
        void unknownReceiverIsRejectedAndSenderUnchanged() {
            for (TransferVariant v : variants()) {
                assertThatThrownBy(() -> v.transfer("A", "ZZZ", new BigDecimal("10.00")))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("no such account: ZZZ");
            }
            assertThat(db.balance("A")).isEqualByComparingTo("100.00");
        }

        @Test
        void insufficientFundsIsRejectedAndNothingMoves() {
            for (TransferVariant v : variants()) {
                assertThatThrownBy(() -> v.transfer("A", "B", new BigDecimal("100.01")))
                        .isInstanceOf(InsufficientFundsException.class);
            }
            assertThat(db.balance("A")).isEqualByComparingTo("100.00");
            assertThat(db.balance("B")).isEqualByComparingTo("50.00");
        }

        @Test
        void wholeBalanceTransferIsAllowed() {
            for (TransferVariant v : variants()) {
                // restore the fixture between variants
                try (Connection c = db.connect()) {
                    Transfers.writeBalance(c, "A", new BigDecimal("100.00"));
                    Transfers.writeBalance(c, "B", new BigDecimal("50.00"));
                    c.commit();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                v.transfer("A", "B", new BigDecimal("100.00"));
                assertThat(db.balance("A")).isEqualByComparingTo("0.00");
                assertThat(db.balance("B")).isEqualByComparingTo("150.00");
            }
        }
    }
}
