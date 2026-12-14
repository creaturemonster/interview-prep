package com.amigoscode.ledger;

/** Raised when a debit would take an account below zero. The balance is left unchanged. */
public class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(String accountId) {
        super("insufficient funds in account " + accountId);
    }
}
