package com.drew.speed.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drew.speed.domain.model.domainError
import com.drew.speed.domain.repository.AuthRepository
import com.drew.speed.domain.validation.AuthValidator
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.common.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegisterUiState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val error: UiText? = null
) {
    val showNameError: Boolean get() = name.isNotEmpty() && !AuthValidator.isValidName(name)
    val showEmailError: Boolean get() = email.isNotBlank() && !AuthValidator.isValidEmail(email)
    val showPasswordError: Boolean get() = password.isNotEmpty() && !AuthValidator.isValidPassword(password)
    val canSubmit: Boolean
        get() = !isLoading &&
            AuthValidator.isValidName(name) &&
            AuthValidator.isValidEmail(email) &&
            AuthValidator.isValidPassword(password)
}

/** Mesmo fluxo do login. Ao contrário do Angular, o erro do servidor aparece na tela. */
@HiltViewModel
class RegisterViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    fun onNameChange(value: String) = _state.update { it.copy(name = value, error = null) }

    fun onEmailChange(value: String) = _state.update { it.copy(email = value, error = null) }

    fun onPasswordChange(value: String) = _state.update { it.copy(password = value, error = null) }

    fun onTogglePasswordVisibility() = _state.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = auth.register(current.name, current.email, current.password)
            _state.update { state ->
                state.copy(isLoading = false, error = result.exceptionOrNull()?.domainError?.toUiText())
            }
        }
    }
}
