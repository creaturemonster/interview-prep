package com.amigoscode.interview.config;

import static org.springframework.security.config.Customizer.withDefaults;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * All authentication lives here, in the filter chain, not in controllers.
 *
 * <ul>
 *   <li>Deny by default: every request must be authenticated, so a future endpoint
 *       is private unless someone explicitly permits it here.</li>
 *   <li>HTTP Basic (RFC 7617): Spring Security parses the header, so malformed
 *       Base64, a missing colon, a case-variant scheme and the charset are handled
 *       correctly and answer 401 rather than 500.</li>
 *   <li>STATELESS: Basic credentials travel on every request, so no session is
 *       created — not even for a rejected request, which would otherwise let an
 *       unauthenticated caller make the server hold one session per request.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .httpBasic(withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** The single admin user, verified against the configured bcrypt hash. */
    @Bean
    UserDetailsService userDetailsService(AdminProperties admin) {
        return new InMemoryUserDetailsManager(
                User.withUsername("admin")
                        .password(admin.passwordHash())
                        .roles("ADMIN")
                        .build());
    }
}
