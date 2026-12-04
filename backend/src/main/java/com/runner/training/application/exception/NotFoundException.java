package com.runner.training.application.exception;

/** Recurso inexistente ou de outro usuário. Vira {@code NOT_FOUND} no GraphQL. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
