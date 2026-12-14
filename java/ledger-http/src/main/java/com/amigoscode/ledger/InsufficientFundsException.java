package com.amigoscode.ledger;

/** Raised when a debit would take an account below zero. Unchecked. */
public class InsufficientFundsException extends RuntimeException {

    private final String accountId;

    public InsufficientFundsException(String accountId) {
        super("insufficient funds in " + accountId);
        this.accountId = accountId;
    }

    public String accountId() {
        return accountId;
    }
}
