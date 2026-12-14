package com.amigoscode.ledger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Stories 1 (accounts) and 2 (transfer). Story 3 lives in LedgerConcurrencyTest,
 *  story 4 in LedgerIdempotencyTest. */
class LedgerTest {

    private Ledger ledger;

    @BeforeEach
    void freshLedger() {
        ledger = new Ledger();
        ledger.open("alice", new BigDecimal("250.00"));
        ledger.open("bob", new BigDecimal("80.00"));
    }

    @Nested
    class Accounts {

        @Test
        void balanceReturnsTheOpeningBalance() {
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
            assertThat(ledger.balance("bob")).isEqualByComparingTo("80.00");
        }

        @Test
        void zeroOpeningBalanceIsAllowed() {
            ledger.open("empty", BigDecimal.ZERO);
            assertThat(ledger.balance("empty")).isEqualByComparingTo("0");
        }

        @Test
        void negativeOpeningBalanceIsRejected() {
            assertThatThrownBy(() -> ledger.open("bad", new BigDecimal("-0.01")))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void duplicateOpenIsRejectedAndTheOriginalSurvives() {
            assertThatThrownBy(() -> ledger.open("alice", new BigDecimal("999")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("alice");
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
        }

        @Test
        void everyOperationRejectsAnUnknownId() {
            assertThatThrownBy(() -> ledger.balance("ghost")).isInstanceOf(AccountNotFoundException.class);
            assertThatThrownBy(() -> ledger.deposit("ghost", BigDecimal.ONE)).isInstanceOf(AccountNotFoundException.class);
            assertThatThrownBy(() -> ledger.withdraw("ghost", BigDecimal.ONE)).isInstanceOf(AccountNotFoundException.class);
        }

        @Test
        void nullAndBlankInputIsRejectedWithoutAnNpe() {
            assertThatThrownBy(() -> ledger.open(null, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.open("  ", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.open("new", null)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.balance(null)).isInstanceOf(AccountNotFoundException.class);
            assertThatThrownBy(() -> ledger.deposit("alice", null)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.withdraw("alice", null)).isInstanceOf(IllegalArgumentException.class);
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
        }

        @Test
        void depositThenWithdrawMovesTheBalance() {
            ledger.deposit("alice", new BigDecimal("10.25"));
            ledger.withdraw("alice", new BigDecimal("60.25"));
            assertThat(ledger.balance("alice")).isEqualByComparingTo("200.00");
        }

        @ParameterizedTest
        @ValueSource(strings = {"0", "-1", "-0.01"})
        void depositAndWithdrawRejectNonPositiveAmounts(String amount) {
            BigDecimal value = new BigDecimal(amount);
            assertThatThrownBy(() -> ledger.deposit("alice", value)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.withdraw("alice", value)).isInstanceOf(IllegalArgumentException.class);
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
        }

        @Test
        void overWithdrawalIsRefusedAndChangesNothing() {
            assertThatThrownBy(() -> ledger.withdraw("alice", new BigDecimal("250.01")))
                    .isInstanceOf(InsufficientFundsException.class);
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
        }

        @Test
        void withdrawingTheExactBalanceEmptiesTheAccount() {
            ledger.withdraw("alice", new BigDecimal("250.00"));
            assertThat(ledger.balance("alice")).isEqualByComparingTo("0");
        }
    }

    @Nested
    class Transfers {

        @Test
        void transferDebitsSourceAndCreditsDestination() {
            ledger.transfer("alice", "bob", new BigDecimal("50.00"));
            assertThat(ledger.balance("alice")).isEqualByComparingTo("200.00");
            assertThat(ledger.balance("bob")).isEqualByComparingTo("130.00");
        }

        @Test
        void transferToSelfIsRejected() {
            assertThatThrownBy(() -> ledger.transfer("alice", "alice", BigDecimal.ONE))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
        }

        @Test
        void insufficientFundsLeavesBothSidesUntouched() {
            assertThatThrownBy(() -> ledger.transfer("bob", "alice", new BigDecimal("80.01")))
                    .isInstanceOf(InsufficientFundsException.class);
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
            assertThat(ledger.balance("bob")).isEqualByComparingTo("80.00");
        }

        @Test
        void unknownEitherSideIsRejectedBeforeAnyDebit() {
            assertThatThrownBy(() -> ledger.transfer("ghost", "bob", BigDecimal.ONE))
                    .isInstanceOf(AccountNotFoundException.class);
            assertThatThrownBy(() -> ledger.transfer("alice", "ghost", BigDecimal.ONE))
                    .isInstanceOf(AccountNotFoundException.class);
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
            assertThat(ledger.balance("bob")).isEqualByComparingTo("80.00");
        }

        @Test
        void badIdsAndAmountsAreRejected() {
            assertThatThrownBy(() -> ledger.transfer(null, "bob", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.transfer("alice", "", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.transfer("alice", "bob", null)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.transfer("alice", "bob", BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ledger.transfer("alice", "bob", new BigDecimal("-3"))).isInstanceOf(IllegalArgumentException.class);
            assertThat(ledger.balance("alice")).isEqualByComparingTo("250.00");
            assertThat(ledger.balance("bob")).isEqualByComparingTo("80.00");
        }

        @Test
        void transferringTheWholeBalanceIsAllowed() {
            ledger.transfer("bob", "alice", new BigDecimal("80.00"));
            assertThat(ledger.balance("bob")).isEqualByComparingTo("0");
            assertThat(ledger.balance("alice")).isEqualByComparingTo("330.00");
        }
    }
}
