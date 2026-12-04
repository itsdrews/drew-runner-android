package com.drew.speed.domain.validation

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AuthValidatorTest {
    @Test
    fun `valida e-mail`() {
        assertTrue(AuthValidator.isValidEmail("drew@speed.com"))
        assertTrue(AuthValidator.isValidEmail("  drew.runner+1@speed.com.br "))
        assertFalse(AuthValidator.isValidEmail("drew@"))
        assertFalse(AuthValidator.isValidEmail("drew speed@x.com"))
    }

    @Test
    fun `senha precisa de 6 caracteres e nome de 3`() {
        assertFalse(AuthValidator.isValidPassword("12345"))
        assertTrue(AuthValidator.isValidPassword("123456"))
        assertFalse(AuthValidator.isValidName(" ab "))
        assertTrue(AuthValidator.isValidName("Ana"))
    }
}
