package com.drew.speed.domain.validation

object AuthValidator {
    const val MIN_NAME_LENGTH = 3
    const val MIN_PASSWORD_LENGTH = 6

    private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(email: String): Boolean = EMAIL.matches(email.trim())

    fun isValidPassword(password: String): Boolean = password.length >= MIN_PASSWORD_LENGTH

    fun isValidName(name: String): Boolean = name.trim().length >= MIN_NAME_LENGTH
}
