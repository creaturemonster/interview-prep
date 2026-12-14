package com.amigoscode.ledger;

/** Raised when an operation names an account id that was never opened. Unchecked. */
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(String accountId) {
        super("unknown account id: " + accountId);
    }
}
