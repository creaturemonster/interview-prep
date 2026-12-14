package com.amigoscode.interview.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Task 14 over HTTP, with the limit shrunk to 3 so the test stays fast (default is 100/min). */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.rate-limit.max-requests=3", "app.rate-limit.window-seconds=60",
        "ratelimit.context=http"})
class RateLimitHttpTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void exceedingTheLimitReturns429WithTheErrorShape() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/api/books").header("X-Client-Id", "http-client"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/books").header("X-Client-Id", "http-client"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.path").value("/api/books"));
    }
}
