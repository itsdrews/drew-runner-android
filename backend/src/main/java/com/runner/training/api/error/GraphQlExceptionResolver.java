package com.runner.training.api.error;

import com.runner.training.application.exception.BusinessRuleException;
import com.runner.training.application.exception.NotFoundException;
import com.runner.training.application.exception.UnauthorizedException;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Component;

/**
 * Classifica as exceções do domínio em {@code errors[].extensions.classification},
 * para que os clientes distingam sessão expirada, dado inválido e recurso inexistente.
 */
@Component
public class GraphQlExceptionResolver extends DataFetcherExceptionResolverAdapter {

    private static final Logger log = LoggerFactory.getLogger(GraphQlExceptionResolver.class);

    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        ErrorType type;
        String message = ex.getMessage();

        if (ex instanceof UnauthorizedException) {
            type = ErrorType.UNAUTHORIZED;
        } else if (ex instanceof NotFoundException) {
            type = ErrorType.NOT_FOUND;
        } else if (ex instanceof BusinessRuleException || ex instanceof IllegalArgumentException) {
            type = ErrorType.BAD_REQUEST;
        } else {
            // Erro inesperado: não vaza detalhes internos para o cliente.
            log.error("Erro inesperado em {}", env.getField().getName(), ex);
            return null; // deixa o Spring devolver INTERNAL_ERROR genérico
        }

        return GraphqlErrorBuilder.newError(env)
                .errorType(type)
                .message(message)
                .build();
    }
}
