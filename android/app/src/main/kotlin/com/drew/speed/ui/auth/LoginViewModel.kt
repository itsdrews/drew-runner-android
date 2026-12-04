package com.drew.speed.ui.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drew.speed.R
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.domainError
import com.drew.speed.domain.repository.AuthRepository
import com.drew.speed.domain.validation.AuthValidator
import com.drew.speed.navigation.LoginRoute
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.common.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val error: UiText? = null,
    val info: UiText? = null
) {
    val showEmailError: Boolean get() = email.isNotBlank() && !AuthValidator.isValidEmail(email)
    val showPasswordError: Boolean get() = password.isNotEmpty() && !AuthValidator.isValidPassword(password)
    val canSubmit: Boolean
        get() = !isLoading && AuthValidator.isValidEmail(email) && AuthValidator.isValidPassword(password)
}

/** Ao dar certo, o token é salvo e a navegação (que observa a sessão) leva à lista. */
@HiltViewModel
class LoginViewModel @Inject constructor(private val auth: AuthRepository, savedStateHandle: SavedStateHandle) :
    ViewModel() {

    private val _state = MutableStateFlow(
        LoginUiState(
            info = UiText.Res(R.string.login_session_expired)
                .takeIf { savedStateHandle.get<Boolean>(LoginRoute.ARG_SESSION_EXPIRED) == true }
        )
    )
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) = _state.update { it.copy(email = value, error = null) }

    fun onPasswordChange(value: String) = _state.update { it.copy(password = value, error = null) }

    fun onTogglePasswordVisibility() = _state.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        _state.update { it.copy(isLoading = true, error = null, info = null) }
        viewModelScope.launch {
            val result = auth.login(current.email, current.password)
            _state.update { state ->
                state.copy(
                    isLoading = false,
                    error = result.exceptionOrNull()?.let { loginError(it.domainError) }
                )
            }
        }
    }

    private fun loginError(error: DomainError): UiText = when (error) {
        is DomainError.Unauthorized -> UiText.Res(R.string.login_error_credentials)
        // Antes do ajuste B2 o backend devolvia credencial errada como erro genérico.
        is DomainError.Unknown -> UiText.Res(R.string.login_error_credentials)
        else -> error.toUiText()
    }
}
