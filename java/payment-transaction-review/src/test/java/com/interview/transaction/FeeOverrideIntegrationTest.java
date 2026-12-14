package com.interview.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Defect 33 (full fix): per-merchant and per-currency fee overrides.
 * Defaults are rate 0.029 and fixed 0.30 (from application.properties).
 * This class configures: merchant-a pays 10% + 1.00; EUR (any merchant) pays 5%
 * with the default fixed fee; merchant-b in EUR pays 20% + 0.
 */
@SpringBootTest(properties = {
    "spring.kafka.listener.auto-startup=false",
    "spring.kafka.bootstrap-servers=localhost:1",
    "spring.kafka.producer.properties.max.block.ms=200",
    "app.outbox.relay.enabled=false",
    "app.fee.merchant-overrides.merchant-a.rate=0.10",
    "app.fee.merchant-overrides.merchant-a.fixed=1.00",
    "app.fee.currency-overrides.EUR.rate=0.05",
    "app.fee.merchant-currency-overrides.merchant-b_EUR.rate=0.20",
    "app.fee.merchant-currency-overrides.merchant-b_EUR.fixed=0"})
@AutoConfigureMockMvc
class FeeOverrideIntegrationTest {

  private static final String URL = "/api/v1/transactions";
  private static final String SECRET = "transaction-service-jwt-signing-secret-2026";

  @Autowired
  private MockMvc mvc;

  @Autowired
  private ObjectMapper objectMapper;

  private static String token(String merchant) {
    String claims = "{\"iss\":\"practice-idp\",\"aud\":\"transaction-service\",\"sub\":\"" + merchant
        + "-api\",\"merchant_id\":\"" + merchant
        + "\",\"scope\":\"transactions:read transactions:write\"}";
    Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
    String header = b64.encodeToString(
        "{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
    String body = b64.encodeToString(claims.getBytes(StandardCharsets.UTF_8));
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return header + "." + body + "."
          + b64.encodeToString(mac.doFinal((header + "." + body).getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private JsonNode create(String merchant, String currency, long amount) throws Exception {
    String body = "{\"reference\": \"fee-" + UUID.randomUUID() + "\", \"amount\": " + amount
        + ", \"currency\": \"" + currency
        + "\", \"cardNumber\": \"4242424242424242\", \"cardHolder\": \"Test Holder\", \"cvv\": \"737\"}";
    MvcResult created = mvc.perform(post(URL).header("Authorization", "Bearer " + token(merchant))
        .contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated()).andReturn();
    return objectMapper.readTree(created.getResponse().getContentAsString());
  }

  @Test
  void merchantOverrideApplies() throws Exception {
    // merchant-a override: 100 * 0.10 + 1.00 = 11.00 (merchant beats currency).
    JsonNode node = create("merchant-a", "EUR", 100);
    assertThat(node.get("fee").decimalValue()).isEqualByComparingTo("11.00");
  }

  @Test
  void currencyOverrideAppliesWhenNoMerchantOverride() throws Exception {
    // merchant-c has no override; EUR override: 100 * 0.05 + 0.30 default fixed = 5.30.
    JsonNode node = create("merchant-c", "EUR", 100);
    assertThat(node.get("fee").decimalValue()).isEqualByComparingTo("5.30");
  }

  @Test
  void merchantCurrencyOverrideIsMostSpecific() throws Exception {
    // merchant-b:EUR override: 100 * 0.20 + 0 = 20.00.
    JsonNode node = create("merchant-b", "EUR", 100);
    assertThat(node.get("fee").decimalValue()).isEqualByComparingTo("20.00");
  }

  @Test
  void defaultFeeAppliesOtherwise() throws Exception {
    // No override for merchant-c in USD: 100 * 0.029 + 0.30 = 3.20.
    JsonNode node = create("merchant-c", "USD", 100);
    assertThat(node.get("fee").decimalValue()).isEqualByComparingTo("3.20");
  }
}
