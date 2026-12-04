package com.runner.training.application.exception;

/** Sessão ausente, expirada ou credenciais inválidas. Vira {@code UNAUTHORIZED} no GraphQL. */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
