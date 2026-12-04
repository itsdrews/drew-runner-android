package com.runner.training.application.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTCreationException;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.runner.training.domain.model.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
public class TokenService {

    static final String ISSUER = "runner-training-api";

    private final String secret;
    private final long expirationMillis;
    private final Clock clock;

    @Autowired
    public TokenService(
            @Value("${api.security.token.secret}") String secret,
            @Value("${api.security.token.expiration}") long expirationMillis) {
        this(secret, expirationMillis, Clock.systemUTC());
    }

    TokenService(String secret, long expirationMillis, Clock clock) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("Defina a variável de ambiente JWT_SECRET.");
        }
        this.secret = secret;
        this.expirationMillis = expirationMillis;
        this.clock = clock;
    }

    public String generateToken(User user) {
        try {
            return JWT.create()
                    .withIssuer(ISSUER)
                    .withSubject(user.getEmail())
                    .withIssuedAt(Instant.now(clock))
                    .withExpiresAt(Instant.now(clock).plusMillis(expirationMillis))
                    .sign(Algorithm.HMAC256(secret));
        } catch (JWTCreationException exception) {
            throw new IllegalStateException("Erro ao gerar token", exception);
        }
    }

    /** Devolve o e-mail do token, ou string vazia se o token for inválido ou estiver expirado. */
    public String validateToken(String token) {
        try {
            return JWT.require(Algorithm.HMAC256(secret))
                    .withIssuer(ISSUER)
                    .build()
                    .verify(token)
                    .getSubject();
        } catch (JWTVerificationException exception) {
            return "";
        }
    }
}
