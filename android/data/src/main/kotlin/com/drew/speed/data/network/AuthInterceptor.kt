package com.drew.speed.data.network

import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import com.drew.speed.data.graphql.LoginMutation
import com.drew.speed.data.graphql.RegisterMutation
import com.drew.speed.data.session.SessionStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** Envia `Authorization: Bearer <token>` em todas as operações, exceto login e cadastro. */
class AuthInterceptor @Inject constructor(
    private val session: SessionStorage,
) : ApolloInterceptor {

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> = flow {
        val isPublic = request.operation is LoginMutation || request.operation is RegisterMutation
        val token = if (isPublic) null else session.currentToken()
        val authorized = if (token == null) {
            request
        } else {
            request.newBuilder().addHttpHeader("Authorization", "Bearer $token").build()
        }
        emitAll(chain.proceed(authorized))
    }
}
