package com.amigoscode.orderapi;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OrderApiTest {

    @Autowired
    MockMvc mvc;

    static String orderBody(String customer) {
        return """
                {
                  "customerId": "%s",
                  "restaurantId": "rest-42",
                  "items": [
                    { "name": "Margherita", "quantity": 2, "priceCents": 950 },
                    { "name": "Cola", "quantity": 1, "priceCents": 250 }
                  ]
                }
                """.formatted(customer);
    }

    static String newCustomer() {
        return "customer-" + UUID.randomUUID();
    }

    String create(String customer) throws Exception {
        MvcResult created = mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(customer)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(created.getResponse().getContentAsString(), "$.id");
    }

    @Test
    void projectIsWiredUp() {
        assertThat(mvc).isNotNull();
    }

    @Test
    void createsAnOrderAndReadsItBack() throws Exception {
        String body = orderBody("customer-1");
        MvcResult created = mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.totalCents").value(2150))
                .andReturn();
        String location = created.getResponse().getHeader("Location");
        assertThat(location).contains("/orders/");

        mvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.totalCents").value(2150));

        mvc.perform(get("/orders/{id}", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
    }

    /** Story 2: list is paged and per-customer, PUT recomputes, cancel is idempotent, PUT after cancel is 409. */
    @Test
    void listsUpdatesAndCancelsOrders() throws Exception {
        String customer = newCustomer();
        String first = create(customer);
        create(customer);
        create(newCustomer());

        mvc.perform(get("/orders").param("customerId", customer).param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.orders", hasSize(1)));
        mvc.perform(get("/orders").param("customerId", customer).param("page", "9").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders", hasSize(0)));
        mvc.perform(get("/orders").param("customerId", " ")).andExpect(status().isBadRequest());
        mvc.perform(get("/orders").param("customerId", customer).param("size", "101"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/orders/{id}", first).contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"items\": [ { \"name\": \"Calzone\", \"quantity\": 1, \"priceCents\": 1100 } ] }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCents").value(1100));

        mvc.perform(post("/orders/{id}/cancel", first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post("/orders/{id}/cancel", first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(put("/orders/{id}", first).contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"items\": [ { \"name\": \"Calzone\", \"quantity\": 1, \"priceCents\": 1100 } ] }"))
                .andExpect(status().isConflict());
    }

    /** Story 3: invalid input is a ProblemDetail naming every invalid field; 404 is a ProblemDetail too. */
    @Test
    void validationErrorsAreProblemDetailsNamingEveryField() throws Exception {
        mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                        { "customerId": " ", "restaurantId": "r",
                          "items": [ { "name": "", "quantity": 0, "priceCents": 0 } ] }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.customerId").isNotEmpty())
                .andExpect(jsonPath("$.errors['items[0].name']").isNotEmpty())
                .andExpect(jsonPath("$.errors['items[0].quantity']").isNotEmpty())
                .andExpect(jsonPath("$.errors['items[0].priceCents']").isNotEmpty());

        for (String fractional : List.of(
                "{ \"name\": \"Pizza\", \"quantity\": 1.5, \"priceCents\": 900 }",
                "{ \"name\": \"Pizza\", \"quantity\": 1, \"priceCents\": 9.99 }")) {
            mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON)
                            .content("{ \"customerId\": \"c\", \"restaurantId\": \"r\", \"items\": [ "
                                    + fractional + " ] }"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }

        mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"customerId\": \"c\", \"restaurantId\": \"r\", \"items\": [ null ] }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['items[0]']").isNotEmpty());

        mvc.perform(get("/orders/{id}", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.instance").value("/orders/00000000-0000-0000-0000-000000000000"));
    }

    /** Story 4: same key + same body replays; same key + different body is 422; keys are per-customer. */
    @Test
    void idempotentRetriesReplayAndConflictsAre422() throws Exception {
        String customer = newCustomer();
        String key = "key-" + UUID.randomUUID();
        MvcResult first = mvc.perform(post("/orders").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody(customer)))
                .andExpect(status().isCreated())
                .andReturn();
        MvcResult replay = mvc.perform(post("/orders").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody(customer)))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat((String) JsonPath.read(replay.getResponse().getContentAsString(), "$.id"))
                .isEqualTo((String) JsonPath.read(first.getResponse().getContentAsString(), "$.id"));
        assertThat(replay.getResponse().getHeader("Location"))
                .isEqualTo(first.getResponse().getHeader("Location"));

        mvc.perform(post("/orders").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(customer).replace("Margherita", "Sushi")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mvc.perform(post("/orders").header("Idempotency-Key", "")
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody(newCustomer())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.idempotencyKey").isNotEmpty());

        mvc.perform(get("/orders").param("customerId", customer))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
