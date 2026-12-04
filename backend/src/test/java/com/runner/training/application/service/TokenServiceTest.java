package com.runner.training.application.service;

import com.auth0.jwt.JWT;
import com.runner.training.domain.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class TokenServiceTest {

    private final User user = new User("Drew", "drew@example.com", "hash");

    @Test
    @DisplayName("A validade do token usa a propriedade de expiração, sem fuso fixo (B6)")
    void expirationUsesProperty() {
        Instant now = Instant.parse("2026-12-03T12:00:00Z");
        Clock clock = Clock.fixed(now, ZoneId.of("America/Manaus"));
        TokenService service = new TokenService("segredo-de-teste-0123456789", 7_200_000L, clock);

        String token = service.generateToken(user);

        assertThat(JWT.decode(token).getExpiresAtAsInstant()).isEqualTo(now.plusSeconds(7200));
    }

    @Test
    @DisplayName("Token expirado é rejeitado")
    void expiredTokenIsRejected() {
        Clock past = Clock.fixed(Instant.now().minusSeconds(3 * 3600), ZoneId.of("UTC"));
        TokenService service = new TokenService("segredo-de-teste-0123456789", 7_200_000L, past);

        assertThat(service.validateToken(service.generateToken(user))).isEmpty();
    }

    @Test
    @DisplayName("Token válido devolve o e-mail")
    void validTokenReturnsEmail() {
        TokenService service = new TokenService("segredo-de-teste-0123456789", 7_200_000L);

        assertThat(service.validateToken(service.generateToken(user))).isEqualTo("drew@example.com");
    }
}
