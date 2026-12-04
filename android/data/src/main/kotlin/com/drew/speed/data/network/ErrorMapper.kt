package com.drew.speed.data.network

import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Error
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.DomainException

/**
 * Converte a resposta do Apollo em dado ou [DomainException].
 * O backend responde HTTP 200 com `errors[].extensions.classification` (ajuste B2).
 */
internal fun <D : Operation.Data, T> ApolloResponse<D>.toResult(transform: (D) -> T?): Result<T> {
    exception?.let { return Result.failure(DomainException(it.toDomainError())) }
    errors?.firstOrNull()?.let { return Result.failure(DomainException(it.toDomainError())) }
    val value = data?.let(transform)
        ?: return Result.failure(DomainException(DomainError.Unknown("Resposta vazia do servidor")))
    return Result.success(value)
}

internal fun Throwable.toDomainError(): DomainError = when (this) {
    is ApolloHttpException -> if (statusCode == 401 || statusCode == 403) {
        DomainError.Unauthorized(null)
    } else {
        DomainError.Unknown("HTTP $statusCode")
    }
    is ApolloNetworkException -> DomainError.Network
    else -> DomainError.Unknown(message)
}

internal fun Error.toDomainError(): DomainError {
    val classification = extensions?.get("classification") as? String
    return when (classification) {
        "UNAUTHORIZED", "FORBIDDEN" -> DomainError.Unauthorized(message)
        "BAD_REQUEST" -> DomainError.InvalidData(message)
        "NOT_FOUND" -> DomainError.NotFound(message)
        else -> DomainError.Unknown(message)
    }
}
