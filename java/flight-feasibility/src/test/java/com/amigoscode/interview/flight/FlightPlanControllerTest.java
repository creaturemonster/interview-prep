package com.amigoscode.interview.flight;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Endpoint tests through MockMvc (in-memory, no real socket): the full contract — feasibility,
 * validation and bad-input handling — without depending on sandbox TCP.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FlightPlanControllerTest {

    private static final String URL = "/api/flights/feasibility";

    private static final String FEASIBLE = """
            {"flightNumber":"IB2570","takeOffTime":"10:30","passengers":180,
             "departureLatitude":41.3851,"departureLongitude":2.1734,
             "arrivalLatitude":51.5074,"arrivalLongitude":-0.1278}
            """;

    @Autowired
    MockMvc mockMvc;

    @Test
    void theReadmeExampleIsFeasible() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(FEASIBLE))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.feasible").value(true))
                .andExpect(jsonPath("$.feedback").isEmpty());
    }

    @Test
    void anInfeasibleFlightIs200WithOneMessagePerBrokenCondition() throws Exception {
        // 8,062 km east, 200 passengers at 10:00: range only.
        String body = """
                {"flightNumber":"IB2570","takeOffTime":"10:00","passengers":200,
                 "departureLatitude":0,"departureLongitude":10,
                 "arrivalLatitude":0,"arrivalLongitude":82.5}
                """;
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feasible").value(false))
                .andExpect(jsonPath("$.feedback", hasSize(1)));
    }

    @Test
    void anEmptyObjectNamesEveryFieldAtOnce() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("flightNumber")))
                .andExpect(content().string(containsString("takeOffTime")))
                .andExpect(content().string(containsString("passengers")))
                .andExpect(content().string(containsString("departureLatitude")))
                .andExpect(content().string(containsString("departureLongitude")))
                .andExpect(content().string(containsString("arrivalLatitude")))
                .andExpect(content().string(containsString("arrivalLongitude")));
    }

    @Test
    void severalProblemsAreReportedTogether() throws Exception {
        String body = """
                {"flightNumber":" ","takeOffTime":"10:00","passengers":0,
                 "departureLatitude":500,"departureLongitude":10,
                 "arrivalLatitude":0,"arrivalLongitude":11}
                """;
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("flightNumber")))
                .andExpect(content().string(containsString("passengers")))
                .andExpect(content().string(containsString("departureLatitude")));
    }

    @Test
    void theCoordinateLimitsThemselvesAreValid() throws Exception {
        String body = """
                {"flightNumber":"IB2570","takeOffTime":"10:00","passengers":100,
                 "departureLatitude":90,"departureLongitude":-180,
                 "arrivalLatitude":-90,"arrivalLongitude":180}
                """;
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    @Test
    void anImpossibleTimeIsAClean400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(FEASIBLE.replace("10:30", "25:99")))
                .andExpect(status().isBadRequest())
                // ProblemDetail is served as application/problem+json — still JSON, no trace.
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @Test
    void aTruncatedBodyIs400AndAnEmptyBodyIs400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{\"flightNumber\":"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aTextPlainBodyIs415() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void aNightDepartureIsInfeasible() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(FEASIBLE.replace("10:30", "02:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feasible").value(false))
                .andExpect(jsonPath("$.feedback", hasSize(1)));
    }
}
