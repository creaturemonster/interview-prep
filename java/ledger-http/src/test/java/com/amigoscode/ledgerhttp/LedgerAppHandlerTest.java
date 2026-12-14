package com.amigoscode.ledgerhttp;

import com.amigoscode.ledger.AccountNotFoundException;
import com.amigoscode.ledger.InsufficientFundsException;
import com.amigoscode.ledger.Ledger;
import com.amigoscode.ledger.TransferReceipt;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Task 3, part one: the HTTP layer alone, against a mocked Ledger. Stub what the ledger
 * returns, verify what the handler passed it, and do not re-test the ledger's money rules
 * here — the ledger's own tests own those.
 */
@ExtendWith(MockitoExtension.class)
class LedgerAppHandlerTest {

    @Mock
    Ledger ledger;

    Javalin app;
    HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void start() {
        app = new LedgerApp(ledger).javalin().start(0);
    }

    @AfterEach
    void stop() {
        app.stop();
    }

    @Test
    void getReturnsTheBalanceTheLedgerReports() throws Exception {
        when(ledger.balance("A")).thenReturn(new BigDecimal("100.00"));

        HttpResponse<String> res = get("/accounts/A");

        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(res.body()).contains("\"id\":\"A\"", "\"balance\":\"100.00\"");
    }

    @Test
    void balanceIsRenderedInPlainNotation() throws Exception {
        when(ledger.balance("A")).thenReturn(new BigDecimal("1E+3"));

        assertThat(get("/accounts/A").body()).contains("\"balance\":\"1000\"");
    }

    @Test
    void unknownAccountMapsTo404() throws Exception {
        when(ledger.balance("ghost")).thenThrow(new AccountNotFoundException("ghost"));

        assertThat(get("/accounts/ghost").statusCode()).isEqualTo(404);
    }

    @Test
    void openPassesIdAndAmountToTheLedgerAndAnswers201() throws Exception {
        when(ledger.balance("A")).thenReturn(new BigDecimal("100.00"));

        HttpResponse<String> res = post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"100.00\"}", null);

        assertThat(res.statusCode()).isEqualTo(201);
        verify(ledger).open("A", new BigDecimal("100.00"));
    }

    @Test
    void duplicateFromTheLedgerMapsTo400() throws Exception {
        doThrow(new IllegalArgumentException("account already exists: A"))
            .when(ledger).open(eq("A"), any());

        assertThat(post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"1\"}", null).statusCode())
            .isEqualTo(400);
    }

    @Test
    void transferPassesAllThreeArgumentsThrough() throws Exception {
        HttpResponse<String> res = post("/transfers",
            "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"30.00\"}", null);

        assertThat(res.statusCode()).isEqualTo(200);
        verify(ledger).transfer("A", "B", new BigDecimal("30.00"));
    }

    @Test
    void transferToUnknownAccountMapsTo404WithTheLedgerMessage() throws Exception {
        doThrow(new AccountNotFoundException("Z")).when(ledger).transfer(eq("A"), eq("Z"), any());

        HttpResponse<String> res = post("/transfers",
            "{\"from\":\"A\",\"to\":\"Z\",\"amount\":\"1\"}", null);

        assertThat(res.statusCode()).isEqualTo(404);
        assertThat(res.body()).contains("no such account: Z");
    }

    @Test
    void insufficientFundsMapsTo422WithTheLedgerMessage() throws Exception {
        doThrow(new InsufficientFundsException("A")).when(ledger).transfer(eq("A"), eq("B"), any());

        HttpResponse<String> res = post("/transfers",
            "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"999\"}", null);

        assertThat(res.statusCode()).isEqualTo(422);
        assertThat(res.body()).contains("insufficient funds in A");
    }

    @Test
    void unparseableOrMissingAmountIs400() throws Exception {
        assertThat(post("/transfers", "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"lots\"}", null)
            .statusCode()).isEqualTo(400);
        assertThat(post("/transfers", "{\"from\":\"A\",\"to\":\"B\"}", null).statusCode())
            .isEqualTo(400);
    }

    @Test
    void negativeAmountReachesTheLedgerRatherThanBeingRuledOnHere() throws Exception {
        // Strict stubs make this meaningful: if the handler short-circuited -1 itself, the
        // stub below would never be used and Mockito would fail this test.
        doThrow(new IllegalArgumentException("amount must be positive"))
            .when(ledger).transfer(eq("A"), eq("B"), eq(new BigDecimal("-1")));

        assertThat(post("/transfers", "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"-1\"}", null)
            .statusCode()).isEqualTo(400);
    }

    @Test
    void malformedBodiesAre400AndNeverTouchTheLedger() throws Exception {
        assertThat(post("/transfers", "not json", null).statusCode()).isEqualTo(400);
        assertThat(post("/transfers", "{\"from\":\"A\",\"to\":\"B\",\"amount\":{}}", null)
            .statusCode()).isEqualTo(400);
        assertThat(post("/accounts", "", null).statusCode()).isEqualTo(400);
        verifyNoInteractions(ledger);
    }

    @Test
    void keyedTransferUsesTheKeyedOverloadAndEchoesTheKey() throws Exception {
        when(ledger.transfer("req-1", "A", "B", new BigDecimal("30.00")))
            .thenReturn(TransferReceipt.success("req-1"));

        HttpResponse<String> res = post("/transfers",
            "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"30.00\"}", "req-1");

        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(res.body()).contains("\"idempotencyKey\":\"req-1\"");
    }

    @Test
    void rememberedFailureIs422WithItsReason() throws Exception {
        when(ledger.transfer("req-2", "A", "B", new BigDecimal("999")))
            .thenReturn(TransferReceipt.failure("req-2", "insufficient funds in A"));

        HttpResponse<String> res = post("/transfers",
            "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"999\"}", "req-2");

        assertThat(res.statusCode()).isEqualTo(422);
        assertThat(res.body()).contains("insufficient funds in A");
    }

    @Test
    void blankKeyFallsBackToThePlainTransfer() throws Exception {
        HttpResponse<String> res = post("/transfers",
            "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"30.00\"}", " ");

        assertThat(res.statusCode()).isEqualTo(200);
        verify(ledger).transfer("A", "B", new BigDecimal("30.00"));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json, String key) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json));
        if (key != null) {
            builder.header("Idempotency-Key", key);
        }
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + app.port() + path);
    }
}
