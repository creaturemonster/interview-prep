package com.amigoscode.ledger;

/** Raised when an operation names an account that was never opened. Unchecked. */
public class AccountNotFoundException extends RuntimeException {

    private final String accountId;

    public AccountNotFoundException(String accountId) {
        super("no such account: " + accountId);
        this.accountId = accountId;
    }

    public String accountId() {
        return accountId;
    }
}
