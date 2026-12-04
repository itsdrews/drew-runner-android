package com.drew.speed.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedSessionStorage @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher,
) : SessionStorage {

    override val token: Flow<String?> = dataStore.data
        .map { prefs -> prefs[KEY]?.let(cipher::decrypt) }
        .distinctUntilChanged()

    override suspend fun currentToken(): String? = token.first()

    override suspend fun save(token: String) {
        val encrypted = cipher.encrypt(token)
        dataStore.edit { it[KEY] = encrypted }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(KEY) }
    }

    private companion object {
        val KEY = stringPreferencesKey("session_token")
    }
}
