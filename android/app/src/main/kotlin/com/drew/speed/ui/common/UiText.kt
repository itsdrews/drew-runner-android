package com.drew.speed.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.drew.speed.R
import com.drew.speed.domain.model.DomainError

/** Texto vindo do ViewModel: um recurso (traduzível) ou uma mensagem pronta do servidor. */
sealed interface UiText {
    data class Res(@param:StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    data class Raw(val text: String) : UiText

    @Composable
    fun asString(): String = when (this) {
        is Res -> stringResource(id, *args.toTypedArray())
        is Raw -> text
    }
}

/** Para mensagens consumidas fora da composição (snackbar). */
fun UiText.resolve(context: android.content.Context): String = when (this) {
    is UiText.Res -> context.getString(id, *args.toTypedArray())
    is UiText.Raw -> text
}

/** Mensagem padrão para um erro de domínio. O backend já devolve as regras de negócio em pt-BR. */
fun DomainError.toUiText(): UiText = when (this) {
    is DomainError.InvalidData -> message?.takeIf { it.isNotBlank() }?.let(UiText::Raw)
        ?: UiText.Res(R.string.error_generic)
    is DomainError.NotFound -> UiText.Res(R.string.error_not_found)
    DomainError.Network -> UiText.Res(R.string.error_network)
    is DomainError.Unauthorized -> UiText.Res(R.string.login_session_expired)
    is DomainError.Unknown -> UiText.Res(R.string.error_generic)
}
