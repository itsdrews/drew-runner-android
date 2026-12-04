package com.runner.training.application.exception;

/** Dado inválido ou regra de negócio violada. Vira {@code BAD_REQUEST} no GraphQL. */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
