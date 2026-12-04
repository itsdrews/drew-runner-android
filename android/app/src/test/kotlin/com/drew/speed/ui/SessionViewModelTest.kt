package com.drew.speed.ui

import com.drew.speed.navigation.SessionViewModel
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class SessionViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = FakeAuthRepository()

    @Test
    fun `acompanha o token salvo`() = runTest {
        val vm = SessionViewModel(auth)
        assertEquals(false, vm.isLoggedIn.value)
        auth.token.value = "jwt"
        assertEquals(true, vm.isLoggedIn.value)
    }

    @Test
    fun `botao Sair nao conta como sessao expirada`() = runTest {
        auth.token.value = "jwt"
        val vm = SessionViewModel(auth)

        vm.logout()

        assertEquals(false, vm.isLoggedIn.value)
        assertFalse(vm.consumeSessionExpired())
    }

    @Test
    fun `token apagado pelo servidor conta como sessao expirada`() = runTest {
        auth.token.value = "jwt"
        val vm = SessionViewModel(auth)

        auth.token.value = null

        assertTrue(vm.consumeSessionExpired())
    }
}
