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
 * Task 4: real-HTTP tests against the running application, exactly as curl would
 * hit it. The test credential is supplied here as a throwaway bcrypt hash, so the
 * suite passes on a machine with no .env and no real secret.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // bcrypt hash of "test-password", cost 4 to keep the tests fast
        properties = "app.admin.password-hash=$2y$04$/al83hyGe4DISaEbpHhB2OTwN8xbo9Fv0qi6Ax.TY0USM88VKiwzy")
class AuthenticationTests {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    private HttpResponse<String> get(String path, String authorization) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String basic(String credentials, Charset charset) {
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(charset));
    }

    private static String basic(String credentials) {
        return basic(credentials, StandardCharsets.UTF_8);
    }

    @Test
    void noHeaderIsChallengedWithBasic() throws Exception {
        HttpResponse<String> response = get("/", null);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate"))
                .hasValueSatisfying(value -> assertThat(value).startsWith("Basic"));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        assertThat(get("/", basic("admin:wrong")).statusCode()).isEqualTo(401);
    }

    @Test
    void wrongUsernameIsRejected() throws Exception {
        assertThat(get("/", basic("root:test-password")).statusCode()).isEqualTo(401);
    }

    @Test
    void correctCredentialsAreAccepted() throws Exception {
        HttpResponse<String> response = get("/", basic("admin:test-password"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("Hello, welcome to the secret storage case!");
    }

    @Test
    void malformedBase64IsRejectedNotAServerError() throws Exception {
        assertThat(get("/", "Basic %%%%").statusCode()).isEqualTo(401);
    }

    @Test
    void credentialsWithoutAColonAreRejectedNotAServerError() throws Exception {
        assertThat(get("/", basic("admin")).statusCode()).isEqualTo(401);
    }

    @Test
    void schemeIsCaseInsensitive() throws Exception {
        String lowercase = "basic " + Base64.getEncoder()
                .encodeToString("admin:test-password".getBytes(StandardCharsets.UTF_8));

        assertThat(get("/", lowercase).statusCode()).isEqualTo(200);
    }

    @Test
    void anyOtherPathRequiresAuthentication() throws Exception {
        assertThat(get("/anything", null).statusCode()).isEqualTo(401);
    }

    @Test
    void noSessionCookieIsIssued() throws Exception {
        assertThat(get("/", basic("admin:test-password")).headers().firstValue("Set-Cookie")).isEmpty();
        assertThat(get("/", null).headers().firstValue("Set-Cookie")).isEmpty();
        assertThat(get("/", basic("admin:wrong")).headers().firstValue("Set-Cookie")).isEmpty();
    }

    @Test
    void theHashItselfIsNotAPassword() throws Exception {
        assertThat(get("/", basic("admin:$2y$04$/al83hyGe4DISaEbpHhB2OTwN8xbo9Fv0qi6Ax.TY0USM88VKiwzy"))
                .statusCode()).isEqualTo(401);
    }
}
