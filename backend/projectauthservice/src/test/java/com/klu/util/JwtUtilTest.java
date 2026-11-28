package com.klu.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.Test;

import com.klu.entity.User;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class JwtUtilTest {

    private static final String TEST_SECRET =
            "unit-test-only-jwt-secret-key-with-at-least-thirty-two-bytes-0001";

    private final JwtUtil jwtUtil = new JwtUtil(TEST_SECRET);

    @Test
    void generatedTokenContainsExpectedIdentityAndRole() {
        User user = new User();
        user.setId(17L);
        user.setUsername("contract-user");
        user.setName("Contract User");
        user.setEmail("contract@example.test");
        user.setRole("STAFF");

        var claims = jwtUtil.validateToken(jwtUtil.generateToken(user));

        assertEquals("contract-user", claims.getSubject());
        assertEquals("STAFF", claims.get("role", String.class));
        assertEquals("contract@example.test", claims.get("email", String.class));
    }

    @Test
    void malformedTokenIsRejected() {
        assertThrows(RuntimeException.class,
                () -> jwtUtil.validateToken("not-a-signed-jwt"));
    }

    @Test
    void expiredTokenIsRejected() {
        Instant now = Instant.now();
        String expired = Jwts.builder()
                .subject("expired-user")
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(
                        TEST_SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThrows(ExpiredJwtException.class,
                () -> jwtUtil.validateToken(expired));
    }
}
