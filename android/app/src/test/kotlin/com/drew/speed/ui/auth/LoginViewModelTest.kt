package com.drew.speed.ui.auth

import androidx.lifecycle.SavedStateHandle
import com.drew.speed.R
import com.drew.speed.domain.model.DomainError
import com.drew.speed.ui.FakeAuthRepository
import com.drew.speed.ui.MainDispatcherExtension
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.failure
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class LoginViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = FakeAuthRepository()
    private val viewModel by lazy { LoginViewModel(auth, SavedStateHandle()) }

    private fun fillValid() {
        viewModel.onEmailChange("drew@speed.com")
        viewModel.onPasswordChange("segredo")
    }

    @Test
    fun `botao so habilita com e-mail valido e senha de 6 caracteres`() {
        assertFalse(viewModel.state.value.canSubmit)
        viewModel.onEmailChange("drew@")
        viewModel.onPasswordChange("123456")
        assertFalse(viewModel.state.value.canSubmit)
        assertTrue(viewModel.state.value.showEmailError)
        viewModel.onEmailChange("drew@speed.com")
        viewModel.onPasswordChange("12345")
        assertFalse(viewModel.state.value.canSubmit)
        viewModel.onPasswordChange("123456")
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun `formulario invalido nao chama o servidor`() {
        viewModel.onEmailChange("drew@speed.com")
        viewModel.submit()
        assertTrue(auth.calls.isEmpty())
    }

    @Test
    fun `mostra carregamento durante a requisicao e entra ao dar certo`() = runTest {
        val gate = CompletableDeferred<Unit>()
        auth.gate = gate
        fillValid()

        viewModel.submit()
        assertTrue(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.canSubmit)

        gate.complete(Unit)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)
        assertEquals("jwt", auth.token.value)
    }

    @Test
    fun `credencial errada mostra a mensagem combinada`() = runTest {
        auth.nextResult = failure(DomainError.Unauthorized("bad credentials"))
        fillValid()

        viewModel.submit()

        assertEquals(UiText.Res(R.string.login_error_credentials), viewModel.state.value.error)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun `sem conexao mostra erro de rede`() = runTest {
        auth.nextResult = failure(DomainError.Network)
        fillValid()

        viewModel.submit()

        assertEquals(UiText.Res(R.string.error_network), viewModel.state.value.error)
    }

    @Test
    fun `chegando por sessao expirada mostra o aviso`() {
        val vm = LoginViewModel(auth, SavedStateHandle(mapOf("sessionExpired" to true)))
        assertEquals(UiText.Res(R.string.login_session_expired), vm.state.value.info)
    }

    @Test
    fun `editar o campo limpa o erro`() = runTest {
        auth.nextResult = failure(DomainError.Unauthorized(null))
        fillValid()
        viewModel.submit()

        viewModel.onPasswordChange("outrasenha")

        assertNull(viewModel.state.value.error)
    }
}
