package com.amigoscode.interview;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * RFC 7617 charset proof: only a CORRECT non-ASCII password can distinguish UTF-8
 * decoding from Latin-1 — a wrong one is rejected either way. The configured hash
 * here is of "pässwörd".
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // bcrypt hash of "pässwörd", cost 4
        properties = "app.admin.password-hash=$2y$04$/CNaxD.pb40yE8OHg0a.pOkEoTUOVbQcIfgsOWpR.78ntgwie3/iu")
class NonAsciiPasswordTests {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    private HttpResponse<String> get(String authorization) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/"))
                .header("Authorization", authorization)
                .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String basic(String credentials, Charset charset) {
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(charset));
    }

    @Test
    void nonAsciiPasswordSentAsUtf8IsAccepted() throws Exception {
        assertThat(get(basic("admin:pässwörd", StandardCharsets.UTF_8)).statusCode()).isEqualTo(200);
    }

    @Test
    void theSamePasswordSentAsLatin1IsRejected() throws Exception {
        assertThat(get(basic("admin:pässwörd", StandardCharsets.ISO_8859_1)).statusCode()).isEqualTo(401);
    }
}
