package com.klu.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;

import io.jsonwebtoken.Claims;
import reactor.core.publisher.Mono;

class JwtGatewayFilterTest {

    @Test
    void setupAdminReachesAuthServiceWithoutGatewayJwt() {
        JwtGatewayFilter filter = new JwtGatewayFilter(mock(JwtUtil.class));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/user/setup-admin").build());
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.filter(exchange, forwardedChain(forwarded)).block();

        assertTrue(forwarded.get());
    }

    @Test
    void corsPreflightDoesNotRequireJwt() {
        JwtGatewayFilter filter = new JwtGatewayFilter(mock(JwtUtil.class));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.options("/user/create-staff").build());
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.filter(exchange, forwardedChain(forwarded)).block();

        assertTrue(forwarded.get());
    }

    @Test
    void swaggerApiDocsReachBackendWithoutGatewayJwt() {
        JwtGatewayFilter filter = new JwtGatewayFilter(mock(JwtUtil.class));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v3/api-docs/auth-service").build());
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.filter(exchange, forwardedChain(forwarded)).block();

        assertTrue(forwarded.get());
    }

    @Test
    void staffCreationStillRequiresJwtAtGateway() {
        JwtGatewayFilter filter = new JwtGatewayFilter(mock(JwtUtil.class));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/user/create-staff").build());
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.filter(exchange, forwardedChain(forwarded)).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertFalse(forwarded.get());
    }

    @Test
    void validJwtAddsAuthenticatedIdentityHeadersBeforeForwarding() {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        Claims claims = mock(Claims.class);
        when(jwtUtil.validateToken("valid-test-token")).thenReturn(claims);
        when(claims.get("id", Long.class)).thenReturn(12L);
        when(claims.get("username", String.class)).thenReturn("test-staff");
        when(claims.get("role", String.class)).thenReturn("STAFF");
        JwtGatewayFilter filter = new JwtGatewayFilter(jwtUtil);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/assignments/my")
                        .header("Authorization", "Bearer valid-test-token")
                        .build());
        AtomicReference<ServerHttpRequest> forwardedRequest = new AtomicReference<>();
        GatewayFilterChain chain = forwarded -> {
            forwardedRequest.set(forwarded.getRequest());
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertEquals("12", forwardedRequest.get().getHeaders().getFirst("X-User-Id"));
        assertEquals("test-staff",
                forwardedRequest.get().getHeaders().getFirst("X-Username"));
        assertEquals("STAFF",
                forwardedRequest.get().getHeaders().getFirst("X-User-Role"));
    }

    private GatewayFilterChain forwardedChain(AtomicBoolean forwarded) {
        return exchange -> {
            forwarded.set(true);
            return Mono.empty();
        };
    }
}
