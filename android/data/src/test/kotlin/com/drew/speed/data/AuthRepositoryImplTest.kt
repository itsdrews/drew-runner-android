package com.drew.speed.data

import com.drew.speed.data.repository.AuthRepositoryImpl
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.User
import com.drew.speed.domain.model.domainError
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AuthRepositoryImplTest : MockServerTest() {

    private val repository by lazy { AuthRepositoryImpl(apollo, session) }

    @Test
    fun `login salva o token e devolve o usuario, sem mandar Authorization`() = runTest {
        session.save("token-antigo")
        enqueueJson(
            """{"data":{"login":{"token":"jwt-123","user":{"id":"7","name":"Drew","email":"drew@speed.com"}}}}"""
        )

        val result = repository.login(" drew@speed.com ", "segredo")

        assertEquals(User("7", "Drew", "drew@speed.com"), result.getOrThrow())
        assertEquals("jwt-123", session.currentToken())
        assertTrue(repository.isLoggedIn.first())
        val request = server.takeRequest()
        assertNull(request.headers.entries.firstOrNull { it.key.equals("Authorization", ignoreCase = true) })
        assertTrue(request.body.utf8().contains("\"email\":\"drew@speed.com\""), "o e-mail vai sem espaços")
    }

    @Test
    fun `credencial invalida vira Unauthorized e nao salva token`() = runTest {
        enqueueError("UNAUTHORIZED", "Credenciais inválidas")

        val result = repository.login("drew@speed.com", "errada")

        assertTrue(result.exceptionOrNull()!!.domainError is DomainError.Unauthorized)
        assertNull(session.currentToken())
        assertFalse(repository.isLoggedIn.first())
    }

    @Test
    fun `cadastro com e-mail repetido traz a mensagem do servidor`() = runTest {
        enqueueError("BAD_REQUEST", "Este e-mail já está cadastrado.")

        val result = repository.register("Drew", "drew@speed.com", "segredo")

        assertEquals(DomainError.InvalidData("Este e-mail já está cadastrado."), result.exceptionOrNull()!!.domainError)
    }

    @Test
    fun `logout apaga o token`() = runTest {
        session.save("jwt")
        repository.logout()
        assertNull(session.currentToken())
    }
}
