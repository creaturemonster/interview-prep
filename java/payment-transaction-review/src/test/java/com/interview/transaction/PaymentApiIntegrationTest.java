package com.interview.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
    "spring.kafka.listener.auto-startup=false",
    "spring.kafka.bootstrap-servers=localhost:1",
    "spring.kafka.producer.properties.max.block.ms=200",
    "app.outbox.relay.enabled=false"})
@AutoConfigureMockMvc
class PaymentApiIntegrationTest {

  private static final String URL = "/api/v1/transactions";
  private static final String SECRET = "transaction-service-jwt-signing-secret-2026";

  @Autowired
  private MockMvc mvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  private static String token(String merchant, String... scopes) {
    String claims = "{\"iss\":\"practice-idp\",\"aud\":\"transaction-service\",\"sub\":\"" + merchant + "-api\",\"merchant_id\":\""
        + merchant + "\",\"scope\":\"" + String.join(" ", scopes) + "\"}";
    return sign(claims, SECRET);
  }

  private static String sign(String claims, String secret) {
    Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
    String header = b64.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
    String body = b64.encodeToString(claims.getBytes(StandardCharsets.UTF_8));
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return header + "." + body + "." + b64.encodeToString(mac.doFinal((header + "." + body).getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static final String A = token("merchant-a", "transactions:read", "transactions:write");
  private static final String B = token("merchant-b", "transactions:read", "transactions:write");
  private static final String B_READ_ONLY = token("merchant-b", "transactions:read");

  private String createBody(String reference, long amount) {
    return "{\"reference\": \"" + reference + "\", \"amount\": " + amount
        + ", \"currency\": \"EUR\", \"cardNumber\": \"4242424242424242\", \"cardHolder\": \"Test Holder\", \"cvv\": \"737\"}";
  }

  private long createOne(String token, long amount) throws Exception {
    MvcResult created = mvc.perform(post(URL).header("Authorization", "Bearer " + token)
        .contentType(MediaType.APPLICATION_JSON).content(createBody("ref-" + UUID.randomUUID(), amount)))
        .andExpect(status().isCreated()).andReturn();
    return objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
  }

  private long createCaptured(String token, long amount) throws Exception {
    MvcResult created = mvc.perform(post(URL).header("Authorization", "Bearer " + token)
        .contentType(MediaType.APPLICATION_JSON).content(createBody("ref-" + UUID.randomUUID(), amount)))
        .andExpect(status().isCreated()).andReturn();
    long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
    mvc.perform(post(URL + "/" + id + "/capture").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    return id;
  }

  @Test
  void getWithoutTokenIs401() throws Exception {
    mvc.perform(get(URL + "/1")).andExpect(status().isUnauthorized());
  }

  @Test
  void tokenWithWrongAudienceIs401() throws Exception {
    String claims = "{\"iss\":\"practice-idp\",\"aud\":\"some-other-service\",\"sub\":\"merchant-a-api\","
        + "\"merchant_id\":\"merchant-a\",\"scope\":\"transactions:read\"}";
    mvc.perform(get(URL + "/1").header("Authorization", "Bearer " + sign(claims, SECRET)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void tokenWithWrongIssuerIs401() throws Exception {
    String claims = "{\"iss\":\"evil-idp\",\"aud\":\"transaction-service\",\"sub\":\"merchant-a-api\","
        + "\"merchant_id\":\"merchant-a\",\"scope\":\"transactions:read\"}";
    mvc.perform(get(URL + "/1").header("Authorization", "Bearer " + sign(claims, SECRET)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void crossMerchantReadIs404() throws Exception {
    long id = createOne(A, 55);
    mvc.perform(get(URL + "/" + id).header("Authorization", "Bearer " + B))
        .andExpect(status().isNotFound());
    mvc.perform(get(URL + "/" + id).header("Authorization", "Bearer " + A))
        .andExpect(status().isOk());
  }

  @Test
  void readOnlyTokenCannotRefund() throws Exception {
    long id = createCaptured(B, 100);
    mvc.perform(post(URL + "/" + id + "/refund").header("Authorization", "Bearer " + B_READ_ONLY)
        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 1}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void statusFilterMatchesAndUnknownStatusIs400() throws Exception {
    createCaptured(A, 10);
    createCaptured(A, 20);
    MvcResult list = mvc.perform(get(URL).param("status", "CAPTURED")
        .header("Authorization", "Bearer " + A)).andExpect(status().isOk()).andReturn();
    JsonNode rows = objectMapper.readTree(list.getResponse().getContentAsString());
    assertThat(rows.size()).isGreaterThanOrEqualTo(2);
    rows.forEach(r -> assertThat(r.get("status").asText()).isEqualTo("CAPTURED"));
    mvc.perform(get(URL).param("status", "NOPE").header("Authorization", "Bearer " + A))
        .andExpect(status().isBadRequest());
  }

  @Test
  void missingTransactionIs404WithJsonBody() throws Exception {
    MvcResult result = mvc.perform(get(URL + "/999999").header("Authorization", "Bearer " + A))
        .andExpect(status().isNotFound()).andReturn();
    assertThat(result.getResponse().getContentType()).contains("json");
  }

  @Test
  void searchCannotInjectSql() throws Exception {
    MvcResult result = mvc.perform(get(URL + "/search").param("reference", "' OR '1'='1")
        .header("Authorization", "Bearer " + A)).andExpect(status().isOk()).andReturn();
    assertThat(objectMapper.readTree(result.getResponse().getContentAsString()).size()).isZero();
  }

  @Test
  void createIgnoresClientSuppliedIdAndHidesCardData() throws Exception {
    long existingId = createOne(A, 15);
    String body = "{\"id\": " + existingId + ", \"status\": \"VOIDED\", \"reference\": \"ref-" + UUID.randomUUID()
        + "\", \"amount\": 25, \"currency\": \"EUR\", \"cardNumber\": \"4242424242424242\", \"cardHolder\": \"Test Holder\", \"cvv\": \"737\"}";
    MvcResult created = mvc.perform(post(URL).header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated()).andReturn();
    String text = created.getResponse().getContentAsString();
    JsonNode node = objectMapper.readTree(text);
    assertThat(node.get("id").asLong()).isNotEqualTo(existingId);
    assertThat(node.get("status").asText()).isEqualTo("AUTHORIZED");
    assertThat(text).doesNotContain("4242424242424242").doesNotContain("737")
        .doesNotContain("cardNumber").doesNotContain("cvv");
    // The pre-existing transaction is untouched.
    mvc.perform(get(URL + "/" + existingId).header("Authorization", "Bearer " + A))
        .andExpect(status().isOk());
    // The CVV is not stored in any table.
    Integer cvvColumns = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE UPPER(COLUMN_NAME) = 'CVV'",
        Integer.class);
    assertThat(cvvColumns).isZero();
  }

  @Test
  void badCreateRequestsAre400() throws Exception {
    mvc.perform(post(URL).header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isBadRequest());
    mvc.perform(post(URL).header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON).content(createBody("ref-x", 0)))
        .andExpect(status().isBadRequest());
    mvc.perform(post(URL).header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"reference\": \"ref-y\", \"amount\": 5, \"cardNumber\": \"4242424242424242\", \"cardHolder\": \"T\", \"cvv\": \"737\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void voidFlow() throws Exception {
    MvcResult created = mvc.perform(post(URL).header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON).content(createBody("ref-" + UUID.randomUUID(), 30)))
        .andExpect(status().isCreated()).andReturn();
    long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
    mvc.perform(get(URL + "/" + id + "/void").header("Authorization", "Bearer " + A));
    JsonNode after = objectMapper.readTree(mvc.perform(get(URL + "/" + id)
        .header("Authorization", "Bearer " + A)).andExpect(status().isOk()).andReturn()
        .getResponse().getContentAsString());
    assertThat(after.get("status").asText()).isEqualTo("AUTHORIZED");
    mvc.perform(post(URL + "/" + id + "/void").header("Authorization", "Bearer " + A))
        .andExpect(status().isOk());
  }

  @Test
  void refundBoundsAndPartialStatus() throws Exception {
    long id = createCaptured(A, 100);
    mvc.perform(post(URL + "/" + id + "/refund").header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": -1}"))
        .andExpect(status().is4xxClientError());
    mvc.perform(post(URL + "/" + id + "/refund").header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 101}"))
        .andExpect(status().is4xxClientError());
    mvc.perform(post(URL + "/" + id + "/refund").header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 40, \"reason\": \"x\"}"))
        .andExpect(status().isOk());
    JsonNode after = objectMapper.readTree(mvc.perform(get(URL + "/" + id)
        .header("Authorization", "Bearer " + A)).andExpect(status().isOk()).andReturn()
        .getResponse().getContentAsString());
    assertThat(after.get("status").asText()).isNotEqualTo("REFUNDED");
    assertThat(after.get("refundedAmount").asDouble()).isEqualTo(40.0);
  }

  @Test
  void refundIdempotencyKeyReplaysAndConflicts() throws Exception {
    long id = createCaptured(A, 100);
    String key = "key-" + UUID.randomUUID();
    MvcResult first = mvc.perform(post(URL + "/" + id + "/refund")
        .header("Authorization", "Bearer " + A).header("Idempotency-Key", key)
        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 30}"))
        .andExpect(status().isOk()).andReturn();
    long refundId = objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asLong();
    MvcResult replay = mvc.perform(post(URL + "/" + id + "/refund")
        .header("Authorization", "Bearer " + A).header("Idempotency-Key", key)
        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 30}"))
        .andExpect(status().isOk()).andReturn();
    assertThat(objectMapper.readTree(replay.getResponse().getContentAsString()).get("id").asLong())
        .isEqualTo(refundId);
    mvc.perform(post(URL + "/" + id + "/refund")
        .header("Authorization", "Bearer " + A).header("Idempotency-Key", key)
        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 31}"))
        .andExpect(status().is4xxClientError());
    JsonNode after = objectMapper.readTree(mvc.perform(get(URL + "/" + id)
        .header("Authorization", "Bearer " + A)).andExpect(status().isOk()).andReturn()
        .getResponse().getContentAsString());
    assertThat(after.get("refundedAmount").asDouble()).isEqualTo(30.0);
  }

  @Test
  void legacyCreatePathIsGone() throws Exception {
    // The legacy /create path is gone: the path pattern only serves GET /{id},
    // so a POST there is 405 (and in no case does it create anything).
    mvc.perform(post(URL + "/create").header("Authorization", "Bearer " + A)
        .contentType(MediaType.APPLICATION_JSON).content(createBody("ref-" + UUID.randomUUID(), 10)))
        .andExpect(status().isMethodNotAllowed());
  }

  @Test
  void refundAmountAsQueryParameterIsGone() throws Exception {
    long id = createCaptured(A, 100);
    // No JSON body, amount only as a query parameter: the legacy form must not refund.
    mvc.perform(post(URL + "/" + id + "/refund").param("amount", "10")
        .header("Authorization", "Bearer " + A))
        .andExpect(status().isBadRequest());
    JsonNode after = objectMapper.readTree(mvc.perform(get(URL + "/" + id)
        .header("Authorization", "Bearer " + A)).andExpect(status().isOk()).andReturn()
        .getResponse().getContentAsString());
    assertThat(after.get("refundedAmount").asDouble()).isEqualTo(0.0);
  }

  @Test
  void twoConcurrentRefundsOf80On100OnlyOneSucceeds() throws Exception {
    long id = createCaptured(A, 100);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch start = new CountDownLatch(1);
    try {
      Future<Integer> f1 = pool.submit(() -> { start.await(); return refundStatus(id, 80); });
      Future<Integer> f2 = pool.submit(() -> { start.await(); return refundStatus(id, 80); });
      start.countDown();
      int s1 = f1.get(); int s2 = f2.get();
      assertThat((s1 >= 200 && s1 < 300) ^ (s2 >= 200 && s2 < 300)).isTrue();
    } finally {
      pool.shutdownNow();
    }
    JsonNode after = objectMapper.readTree(mvc.perform(get(URL + "/" + id)
        .header("Authorization", "Bearer " + A)).andExpect(status().isOk()).andReturn()
        .getResponse().getContentAsString());
    assertThat(after.get("refundedAmount").asDouble()).isEqualTo(80.0);
  }

  private int refundStatus(long id, long amount) {
    try {
      return mvc.perform(post(URL + "/" + id + "/refund").header("Authorization", "Bearer " + A)
          .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": " + amount + "}"))
          .andReturn().getResponse().getStatus();
    } catch (Exception e) {
      return 500;
    }
  }
}
