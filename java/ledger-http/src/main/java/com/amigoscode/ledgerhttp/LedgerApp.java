package com.amigoscode.ledgerhttp;

import com.amigoscode.ledger.AccountNotFoundException;
import com.amigoscode.ledger.InsufficientFundsException;
import com.amigoscode.ledger.Ledger;
import com.amigoscode.ledger.TransferReceipt;
import com.fasterxml.jackson.core.JsonProcessingException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Map;

/**
 * HTTP front end for {@link Ledger}. Thin by design: a handler parses the request, calls the
 * ledger, and renders the result. It contains no money rules — if a rule appears here, it is
 * duplicated, and the ledger is the place for it.
 *
 * <p>Every exception-to-status mapping is registered once in {@link #javalin()}; handlers
 * never catch. Money crosses the wire as a JSON string so no client ever sees a {@code double}
 * approximation of it, and balances are rendered with {@code toPlainString()} so
 * {@code 1E+3} leaves as {@code "1000"}.
 */
public final class LedgerApp {

    private final Ledger ledger;

    public LedgerApp(Ledger ledger) {
        this.ledger = ledger;
    }

    /** Build the app without starting it, so tests can start it on any port. */
    public Javalin javalin() {
        Javalin app = Javalin.create(config -> config.showJavalinBanner = false);

        app.post("/accounts", this::openAccount);
        app.get("/accounts/{id}", this::getAccount);
        app.post("/transfers", this::transfer);

        // The one place exceptions become status codes.
        app.exception(AccountNotFoundException.class,
            (e, ctx) -> respondError(ctx, HttpStatus.NOT_FOUND, e.getMessage()));
        app.exception(InsufficientFundsException.class,
            (e, ctx) -> respondError(ctx, HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage()));
        app.exception(IllegalArgumentException.class,
            (e, ctx) -> respondError(ctx, HttpStatus.BAD_REQUEST, e.getMessage()));
        // A body that is not JSON, or whose shape does not fit the request record, is the
        // client's error (400), never a 500.
        app.exception(JsonProcessingException.class,
            (e, ctx) -> respondError(ctx, HttpStatus.BAD_REQUEST, "malformed request body"));
        return app;
    }

    public record OpenAccountRequest(String id, String openingBalance) {
    }

    public record TransferRequest(String from, String to, String amount) {
    }

    public record AccountResponse(String id, String balance) {
    }

    private void openAccount(Context ctx) {
        OpenAccountRequest request = ctx.bodyAsClass(OpenAccountRequest.class);
        ledger.open(request.id(), parseMoney(request.openingBalance()));
        ctx.status(HttpStatus.CREATED)
            .json(new AccountResponse(request.id(), ledger.balance(request.id()).toPlainString()));
    }

    private void getAccount(Context ctx) {
        String id = ctx.pathParam("id");
        ctx.json(new AccountResponse(id, ledger.balance(id).toPlainString()));
    }

    private void transfer(Context ctx) {
        TransferRequest request = ctx.bodyAsClass(TransferRequest.class);
        BigDecimal amount = parseMoney(request.amount());
        String key = ctx.header("Idempotency-Key");
        if (key == null || key.isBlank()) {
            ledger.transfer(request.from(), request.to(), amount);
            ctx.json(Map.of("status", "ok"));
            return;
        }
        // Keyed path: the ledger remembers the first outcome per key, so a retry replays it.
        // In production that key store is Postgres or Redis with a TTL, not a map in memory.
        TransferReceipt receipt = ledger.transfer(key, request.from(), request.to(), amount);
        if (receipt.succeeded()) {
            ctx.json(Map.of("status", "ok", "idempotencyKey", key));
        } else {
            ctx.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .json(Map.of("error", receipt.reason(), "idempotencyKey", key));
        }
    }

    /** A missing amount is a client error (400 via the mapping above), never an NPE. */
    private static BigDecimal parseMoney(String value) {
        if (value == null) {
            throw new IllegalArgumentException("amount is required");
        }
        return new BigDecimal(value);
    }

    private static void respondError(Context ctx, HttpStatus status, String message) {
        ctx.status(status).json(Map.of("error", message == null ? status.getMessage() : message));
    }

    public static void main(String[] args) {
        Ledger ledger = new Ledger();
        ledger.open("A", new BigDecimal("100.00"));
        ledger.open("B", new BigDecimal("50.00"));
        new LedgerApp(ledger).javalin().start(7070);
        System.out.println("Try: curl -s localhost:7070/accounts/A");
    }
}
