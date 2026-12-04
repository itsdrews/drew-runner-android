package com.drew.speed.data.repository

import com.apollographql.apollo.ApolloClient
import com.drew.speed.data.graphql.LoginMutation
import com.drew.speed.data.graphql.RegisterMutation
import com.drew.speed.data.graphql.type.LoginInput
import com.drew.speed.data.graphql.type.UserInput
import com.drew.speed.data.network.toResult
import com.drew.speed.data.session.SessionStorage
import com.drew.speed.domain.model.User
import com.drew.speed.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val apollo: ApolloClient,
    private val session: SessionStorage,
) : AuthRepository {

    override val isLoggedIn: Flow<Boolean> = session.token.map { it != null }.distinctUntilChanged()

    override suspend fun login(email: String, password: String): Result<User> =
        apollo.mutation(LoginMutation(LoginInput(email = email.trim(), password = password)))
            .execute()
            .toResult { data -> data.login?.let { Auth(it.token, it.user?.id, it.user?.name, it.user?.email) } }
            .mapCatching { it.persist() }

    override suspend fun register(name: String, email: String, password: String): Result<User> =
        apollo.mutation(RegisterMutation(UserInput(name = name.trim(), email = email.trim(), password = password)))
            .execute()
            .toResult { data -> data.register?.let { Auth(it.token, it.user?.id, it.user?.name, it.user?.email) } }
            .mapCatching { it.persist() }

    override suspend fun logout() {
        session.clear()
    }

    private data class Auth(val token: String?, val id: String?, val name: String?, val email: String?)

    private suspend fun Auth.persist(): User {
        val token = requireNotNull(token) { "O servidor não devolveu o token" }
        session.save(token)
        return User(id = id.orEmpty(), name = name.orEmpty(), email = email.orEmpty())
    }
}
