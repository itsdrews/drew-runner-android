package com.drew.speed.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drew.speed.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Guarda de autenticação (o `authGuard` do Angular): a navegação reage a [isLoggedIn].
 * O token some no logout ou quando o backend responde `UNAUTHORIZED`.
 */
@HiltViewModel
class SessionViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {

    /** `null` enquanto a sessão salva ainda não foi lida. */
    val isLoggedIn: StateFlow<Boolean?> = auth.isLoggedIn.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var userRequestedLogout = false

    fun logout() {
        userRequestedLogout = true
        viewModelScope.launch { auth.logout() }
    }

    /** Diz se a última saída foi expiração da sessão (e não o botão "Sair"), e zera o motivo. */
    fun consumeSessionExpired(): Boolean {
        val expired = !userRequestedLogout
        userRequestedLogout = false
        return expired
    }
}
