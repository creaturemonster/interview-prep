package com.amigoscode.interview.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Admin credential configuration, bound from {@code app.admin.*}.
 *
 * <p>The only credential material the application holds is a bcrypt hash, supplied
 * through the {@code ADMIN_PASSWORD_HASH} environment variable (see
 * {@code application.yml} and {@code .env.example}). Nothing secret is committed.
 *
 * <p>Validation runs at startup so a missing or malformed value fails fast, before
 * the app can serve a single request with the wrong credential.
 */
@Validated
@ConfigurationProperties("app.admin")
public record AdminProperties(
        @NotBlank(message = "is not set: export ADMIN_PASSWORD_HASH with a bcrypt hash of the admin password, see .env.example")
        String passwordHash) {

    public AdminProperties {
        // Belt and braces alongside the @AssertTrue check below: constructor
        // validation runs on every binding, so a plaintext value can never be
        // carried into the application, whatever validation path is in play.
        if (passwordHash != null && !passwordHash.isBlank()
                && !passwordHash.matches("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$")) {
            throw new IllegalStateException(
                    "app.admin.password-hash must be a bcrypt hash: ADMIN_PASSWORD_HASH must hold a bcrypt hash "
                            + "(for example generated with htpasswd -bnBC 12), not the plaintext password; "
                            + "if a real password was supplied here, treat it as leaked and rotate it");
        }
    }

    /** Bcrypt hashes look like $2a$/$2b$/$2y$ followed by a two-digit cost and 53 chars. */
    @AssertTrue(message = "must be a bcrypt hash: ADMIN_PASSWORD_HASH must hold a bcrypt hash (for example generated with htpasswd -bnBC 12), not the plaintext password; if a real password was pasted here, treat it as leaked and rotate it")
    boolean passwordHashIsBcrypt() {
        if (passwordHash == null || passwordHash.isBlank()) {
            return true; // @NotBlank reports the missing value; do not mask its message
        }
        return passwordHash.matches("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");
    }
}
