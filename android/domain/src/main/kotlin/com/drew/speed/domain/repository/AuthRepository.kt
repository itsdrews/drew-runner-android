package com.drew.speed.domain.repository

import com.drew.speed.domain.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    /** `true` enquanto houver um token salvo. Vira `false` no logout ou quando a sessão expira. */
    val isLoggedIn: Flow<Boolean>

    suspend fun login(email: String, password: String): Result<User>

    suspend fun register(name: String, email: String, password: String): Result<User>

    suspend fun logout()
}
