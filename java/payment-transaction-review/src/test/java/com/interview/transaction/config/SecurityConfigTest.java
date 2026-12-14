package com.interview.transaction.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Defect 16 (full fix): with no secret configured the decoder must fail closed,
 * never fall back to a default committed in the repository.
 */
class SecurityConfigTest {

  private SecurityConfig configWith(String secret) {
    SecurityConfig config = new SecurityConfig();
    ReflectionTestUtils.setField(config, "jwtSecret", secret);
    ReflectionTestUtils.setField(config, "jwtIssuer", "practice-idp");
    ReflectionTestUtils.setField(config, "jwtAudience", "transaction-service");
    return config;
  }

  @Test
  void missingSecretFailsClosed() {
    assertThatThrownBy(() -> configWith(null).jwtDecoder())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("JWT_SECRET");
    assertThatThrownBy(() -> configWith("").jwtDecoder())
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> configWith("   ").jwtDecoder())
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void configuredSecretBuildsDecoder() {
    // 43 characters, the test-only secret also used by the integration tests.
    configWith("transaction-service-jwt-signing-secret-2026").jwtDecoder();
  }
}
