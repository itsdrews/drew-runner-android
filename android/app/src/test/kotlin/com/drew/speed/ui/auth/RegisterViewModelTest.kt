package com.drew.speed.ui.auth

import com.drew.speed.domain.model.DomainError
import com.drew.speed.ui.FakeAuthRepository
import com.drew.speed.ui.MainDispatcherExtension
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.failure
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class RegisterViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = FakeAuthRepository()
    private val viewModel by lazy { RegisterViewModel(auth) }

    private fun fill(name: String = "Drew") {
        viewModel.onNameChange(name)
        viewModel.onEmailChange("drew@speed.com")
        viewModel.onPasswordChange("segredo")
    }

    @Test
    fun `nome precisa de 3 caracteres`() {
        fill(name = "Dr")
        assertFalse(viewModel.state.value.canSubmit)
        assertTrue(viewModel.state.value.showNameError)
        viewModel.onNameChange("Drew")
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun `cadastro bem-sucedido salva a sessao`() = runTest {
        fill()
        viewModel.submit()
        assertEquals(listOf("Drew", "drew@speed.com", "segredo"), auth.calls.single())
        assertEquals("jwt", auth.token.value)
    }

    @Test
    fun `erro do servidor aparece na tela`() = runTest {
        auth.nextResult = failure(DomainError.InvalidData("Este e-mail já está cadastrado."))
        fill()

        viewModel.submit()

        assertEquals(UiText.Raw("Este e-mail já está cadastrado."), viewModel.state.value.error)
        assertFalse(viewModel.state.value.isLoading)
    }
}
