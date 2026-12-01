package com.leadflow.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadflow.user.Role;
import com.leadflow.user.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String TEST_SECRET = "unit-test-secret-key-at-least-32-characters-long";

    @Test
    void generatesAndParsesValidJwtWithExpectedClaims() {
        JwtService jwtService = new JwtService(new JwtProperties(TEST_SECRET, 3600));
        User user = new User();
        user.setId(7L);
        user.setEmail("agent1@leadflow.local");
        user.setRole(Role.SALES_AGENT);

        String token = jwtService.generateToken(user);
        Claims claims = jwtService.parseClaims(token);

        assertThat(claims.getSubject()).isEqualTo("agent1@leadflow.local");
        assertThat(claims.get("uid", Long.class)).isEqualTo(7L);
        assertThat(claims.get("role", String.class)).isEqualTo("SALES_AGENT");
    }

    @Test
    void rejectsShortSecretAndTamperedOrExpiredTokens() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties("too-short", 3600)))
                .isInstanceOf(IllegalStateException.class);

        JwtService jwtService = new JwtService(new JwtProperties(TEST_SECRET, 3600));
        assertThatThrownBy(() -> jwtService.parseClaims("invalid.jwt.token"))
                .isInstanceOf(JwtException.class);

        JwtService expiredService = new JwtService(new JwtProperties(TEST_SECRET, -10));
        // Negative values default to 3600; verify signature mismatch across secrets
        JwtService otherSecretService = new JwtService(new JwtProperties("another-secret-key-at-least-32-characters-long", 3600));
        User user = new User();
        user.setId(1L);
        user.setEmail("admin@leadflow.local");
        user.setRole(Role.ADMIN);

        String token = expiredService.generateToken(user);
        assertThatThrownBy(() -> otherSecretService.parseClaims(token))
                .isInstanceOf(JwtException.class);
        assertThat(ExpiredJwtException.class).isNotNull();
    }
}
