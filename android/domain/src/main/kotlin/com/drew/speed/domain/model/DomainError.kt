package com.drew.speed.domain.model

/** Erros que a UI sabe tratar, já traduzidos a partir da classificação do GraphQL. */
sealed interface DomainError {
    /** Sessão expirada ou credenciais inválidas (`UNAUTHORIZED`). */
    data class Unauthorized(val message: String?) : DomainError

    /** Dado rejeitado pelo backend (`BAD_REQUEST`). */
    data class InvalidData(val message: String?) : DomainError

    /** Recurso inexistente ou de outro usuário (`NOT_FOUND`). */
    data class NotFound(val message: String?) : DomainError

    /** Sem conexão ou servidor fora do ar. */
    data object Network : DomainError

    data class Unknown(val message: String?) : DomainError
}

class DomainException(val error: DomainError) : Exception(error.toString())

val Throwable.domainError: DomainError
    get() = (this as? DomainException)?.error ?: DomainError.Unknown(message)
