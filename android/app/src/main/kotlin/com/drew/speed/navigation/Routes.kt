package com.drew.speed.navigation

import kotlinx.serialization.Serializable

/** [sessionExpired] mostra o aviso de sessão expirada ao voltar para o login. */
@Serializable
data class LoginRoute(val sessionExpired: Boolean = false) {
    companion object {
        /** O Navigation guarda cada argumento no SavedStateHandle com o nome da propriedade. */
        const val ARG_SESSION_EXPIRED = "sessionExpired"
    }
}

@Serializable
data object RegisterRoute

@Serializable
data object WorkoutsRoute

/** Sem [id]: criação. Com [id]: edição. */
@Serializable
data class WorkoutFormRoute(val id: String? = null) {
    companion object {
        const val ARG_ID = "id"
    }
}
