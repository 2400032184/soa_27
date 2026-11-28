package com.klu.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class GatewayIntegrationTest {

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private WebTestClient webTestClient;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Test
    void configuredRoutesUseExistingServiceIds() {
        List<Route> routes = routeLocator.getRoutes().collectList().block();
        org.junit.jupiter.api.Assertions.assertNotNull(routes);

        assertEquals("lb://projectauthservice",
                route(routes, "auth-service").getUri().toString());
        assertEquals("lb://projectcomplaintservice",
                route(routes, "complaint-service").getUri().toString());
        assertEquals("lb://projectassignmentservice",
                route(routes, "assignment-service").getUri().toString());
        assertEquals("lb://projectnotificationservice",
                route(routes, "notification-service").getUri().toString());
    }

    @Test
    void routeToUnavailableComplaintServiceReturnsGatewayFailure() {
        webTestClient.get()
                .uri("/complaints/1")
                .header("Authorization", "Bearer " + createToken())
                .exchange()
                .expectStatus()
                .is5xxServerError();
    }

    @Test
    void protectedRouteRejectsMissingTokenAndUnknownRouteReturnsNotFound()
            throws Exception {
        webTestClient.get()
                .uri("/complaints/1")
                .exchange()
                .expectStatus()
                .isUnauthorized();

        webTestClient.get()
                .uri("/not-a-resolvenow-route")
                .header("Authorization", "Bearer " + createToken())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    private String createToken() {
        SecretKey key = Keys.hmacShaKeyFor(
                jwtSecret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .claim("id", 1L)
                .claim("username", "test-user")
                .claim("role", "USER")
                .subject("test-user")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(key)
                .compact();
    }

    private Route route(List<Route> routes, String id) {
        return routes.stream()
                .filter(route -> route.getId().equals(id))
                .findFirst()
                .orElseThrow();
    }
}
