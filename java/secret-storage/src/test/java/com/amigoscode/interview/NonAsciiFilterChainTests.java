package com.amigoscode.interview;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * In-memory counterpart of NonAsciiPasswordTests: the configured hash is of
 * "pässwörd", so only UTF-8 decoding of the header can produce a match.
 */
@SpringBootTest(properties = "app.admin.password-hash=$2y$04$/CNaxD.pb40yE8OHg0a.pOkEoTUOVbQcIfgsOWpR.78ntgwie3/iu")
@AutoConfigureMockMvc
class NonAsciiFilterChainTests {

    @Autowired
    private MockMvc mvc;

    private static String basic(String credentials, Charset charset) {
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(charset));
    }

    @Test
    void nonAsciiPasswordSentAsUtf8IsAccepted() throws Exception {
        mvc.perform(get("/").header("Authorization", basic("admin:pässwörd", StandardCharsets.UTF_8)))
                .andExpect(status().isOk());
    }

    @Test
    void theSamePasswordSentAsLatin1IsRejected() throws Exception {
        mvc.perform(get("/").header("Authorization", basic("admin:pässwörd", StandardCharsets.ISO_8859_1)))
                .andExpect(status().isUnauthorized());
    }
}
