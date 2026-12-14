package com.amigoscode.ledgerhttp;

import com.amigoscode.ledger.Ledger;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Task 3, part two (and the end-to-end halves of Tasks 1, 2 and 4): the real Ledger behind
 * the real server, started on a random port and driven with {@link HttpClient}.
 */
class LedgerAppEndToEndTest {

    Javalin app;
    HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void start() {
        app = new LedgerApp(new Ledger()).javalin().start(0);
    }

    @AfterEach
    void stop() {
        app.stop();
    }

    @Test
    void openThenReadBack() throws Exception {
        HttpResponse<String> created = post("/accounts",
            "{\"id\":\"A\",\"openingBalance\":\"100.00\"}", null);
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.body()).contains("\"balance\":\"100.00\"");
        assertThat(get("/accounts/A").body()).contains("\"balance\":\"100.00\"");
    }

    @Test
    void duplicateIs400AndUnknownIs404() throws Exception {
        post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"1\"}", null);
        assertThat(post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"1\"}", null).statusCode())
            .isEqualTo(400);
        assertThat(get("/accounts/Z").statusCode()).isEqualTo(404);
    }

    @Test
    void transferMovesMoneyBetweenAccounts() throws Exception {
        post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"100.00\"}", null);
        post("/accounts", "{\"id\":\"B\",\"openingBalance\":\"0\"}", null);

        assertThat(post("/transfers", "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"30.00\"}", null)
            .statusCode()).isEqualTo(200);
        assertThat(get("/accounts/A").body()).contains("\"balance\":\"70.00\"");
        assertThat(get("/accounts/B").body()).contains("\"balance\":\"30.00\"");
    }

    @Test
    void insufficientFundsIs422AndMissingIdIs400() throws Exception {
        post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"10.00\"}", null);
        post("/accounts", "{\"id\":\"B\",\"openingBalance\":\"0\"}", null);

        assertThat(post("/transfers", "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"99\"}", null)
            .statusCode()).isEqualTo(422);
        assertThat(post("/transfers", "{\"to\":\"B\",\"amount\":\"1\"}", null).statusCode())
            .isEqualTo(400);
        assertThat(post("/transfers", "{\"from\":\"A\",\"amount\":\"1\"}", "req-11").statusCode())
            .isEqualTo(400);
    }

    @Test
    void threeRetriesWithOneKeyMoveMoneyOnce() throws Exception {
        post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"100.00\"}", null);
        post("/accounts", "{\"id\":\"B\",\"openingBalance\":\"0\"}", null);
        String body = "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"30.00\"}";

        for (int i = 0; i < 3; i++) {
            assertThat(post("/transfers", body, "req-42").statusCode()).isEqualTo(200);
        }
        assertThat(get("/accounts/A").body()).contains("\"balance\":\"70.00\"");
        assertThat(get("/accounts/B").body()).contains("\"balance\":\"30.00\"");
    }

    @Test
    void failedKeyedTransferReplaysTheFailureAfterFunding() throws Exception {
        post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"10.00\"}", null);
        post("/accounts", "{\"id\":\"B\",\"openingBalance\":\"0\"}", null);
        String body = "{\"from\":\"A\",\"to\":\"B\",\"amount\":\"30.00\"}";

        assertThat(post("/transfers", body, "req-7").statusCode()).isEqualTo(422);
        post("/accounts", "{\"id\":\"C\",\"openingBalance\":\"50.00\"}", null);
        assertThat(post("/transfers", "{\"from\":\"C\",\"to\":\"A\",\"amount\":\"50.00\"}", null)
            .statusCode()).isEqualTo(200);
        // A now holds 60.00, so a fresh attempt would succeed; only the remembered
        // outcome can still answer 422.
        assertThat(post("/transfers", body, "req-7").statusCode()).isEqualTo(422);
        assertThat(get("/accounts/A").body()).contains("\"balance\":\"60.00\"");
        assertThat(get("/accounts/B").body()).contains("\"balance\":\"0\"");
    }

    @Test
    void keyedBadRequestsKeepTheirStatusAndAreNotRemembered() throws Exception {
        post("/accounts", "{\"id\":\"A\",\"openingBalance\":\"100.00\"}", null);
        String body = "{\"from\":\"A\",\"to\":\"Z\",\"amount\":\"30.00\"}";

        assertThat(post("/transfers", body, "req-9").statusCode()).isEqualTo(404);
        assertThat(post("/transfers", "{\"from\":\"A\",\"to\":\"Z\",\"amount\":\"-1\"}", "req-10")
            .statusCode()).isEqualTo(400);

        post("/accounts", "{\"id\":\"Z\",\"openingBalance\":\"0\"}", null);
        assertThat(post("/transfers", body, "req-9").statusCode()).isEqualTo(200);
        assertThat(get("/accounts/Z").body()).contains("\"balance\":\"30.00\"");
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
