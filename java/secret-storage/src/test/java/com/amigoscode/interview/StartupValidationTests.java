package com.amigoscode.interview;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** Startup must fail fast, with a message that names the missing/misused variable. */
class StartupValidationTests {

    @Test
    void refusesToStartWithoutAHash() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(SecretStorageApplication.class)
                .run("--app.admin.password-hash=", "--server.port=0")
                .close())
                .rootCause()
                .hasMessageContaining("passwordHash")
                .hasMessageContaining("ADMIN_PASSWORD_HASH");
    }

    @Test
    void refusesToStartWithAPlaintextPasswordInTheHashProperty() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(SecretStorageApplication.class)
                .run("--app.admin.password-hash=SuperSecretPassword123!", "--server.port=0")
                .close())
                .rootCause()
                .hasMessageContaining("must be a bcrypt hash");
    }
}
