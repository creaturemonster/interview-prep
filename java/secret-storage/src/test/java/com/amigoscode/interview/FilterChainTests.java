package com.amigoscode.interview;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The same authentication behaviour as AuthenticationTests, exercised through
 * the real Spring Security filter chain in-memory (no socket). This suite runs
 * in environments where direct TCP is unavailable; AuthenticationTests remains
 * the real-HTTP proof where sockets are allowed.
 */
@SpringBootTest(properties = "app.admin.password-hash=$2y$04$/al83hyGe4DISaEbpHhB2OTwN8xbo9Fv0qi6Ax.TY0USM88VKiwzy")
@AutoConfigureMockMvc
class FilterChainTests {

    @Autowired
    private MockMvc mvc;

    private static String raw(String credentials) {
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void noHeaderIsChallenged() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.startsWith("Basic")));
    }

    @Test
    void correctCredentialsAreAccepted() throws Exception {
        mvc.perform(get("/").with(httpBasic("admin", "test-password")))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello, welcome to the secret storage case!"));
    }

    @Test
    void wrongPasswordAndWrongUserAreRejected() throws Exception {
        mvc.perform(get("/").with(httpBasic("admin", "wrong"))).andExpect(status().isUnauthorized());
        mvc.perform(get("/").with(httpBasic("root", "test-password"))).andExpect(status().isUnauthorized());
    }

    @Test
    void malformedHeadersAreRejectedNotServerErrors() throws Exception {
        mvc.perform(get("/").header("Authorization", "Basic %%%%")).andExpect(status().isUnauthorized());
        mvc.perform(get("/").header("Authorization", raw("admin"))).andExpect(status().isUnauthorized());
    }

    @Test
    void schemeIsCaseInsensitive() throws Exception {
        String lowercase = "basic " + Base64.getEncoder()
                .encodeToString("admin:test-password".getBytes(StandardCharsets.UTF_8));
        mvc.perform(get("/").header("Authorization", lowercase)).andExpect(status().isOk());
    }

    @Test
    void anyOtherPathRequiresAuthentication() throws Exception {
        mvc.perform(get("/anything")).andExpect(status().isUnauthorized());
    }

    @Test
    void theHashItselfIsNotAPassword() throws Exception {
        mvc.perform(get("/").with(httpBasic("admin",
                        "$2y$04$/al83hyGe4DISaEbpHhB2OTwN8xbo9Fv0qi6Ax.TY0USM88VKiwzy")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void noSessionCookieIsIssued() throws Exception {
        mvc.perform(get("/").with(httpBasic("admin", "test-password")))
                .andExpect(header().doesNotExist("Set-Cookie"));
        mvc.perform(get("/")).andExpect(header().doesNotExist("Set-Cookie"));
    }
}
