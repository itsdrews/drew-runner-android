package com.drew.speed.data.session

import kotlinx.coroutines.flow.Flow

/** Guarda o JWT da sessão. A implementação real cifra o token com uma chave do Android Keystore. */
interface SessionStorage {
    val token: Flow<String?>

    suspend fun currentToken(): String?

    suspend fun save(token: String)

    suspend fun clear()
}
