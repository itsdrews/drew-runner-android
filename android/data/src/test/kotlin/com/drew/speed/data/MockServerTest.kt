package com.drew.speed.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.mockserver.MockServer
import com.apollographql.mockserver.enqueueString
import com.drew.speed.data.network.AuthInterceptor
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach

/** Base dos testes que falam com um servidor GraphQL de mentira. */
abstract class MockServerTest {
    protected lateinit var server: MockServer
    protected lateinit var apollo: ApolloClient
    protected val session = FakeSessionStorage()

    @BeforeEach
    fun startServer() {
        server = MockServer()
        apollo = ApolloClient.Builder()
            .serverUrl(runBlocking { server.url() })
            .addInterceptor(AuthInterceptor(session))
            .build()
    }

    @AfterEach
    fun stopServer() {
        apollo.close()
        server.close()
    }

    protected fun enqueueJson(json: String) = server.enqueueString(json, contentType = "application/json")

    protected fun enqueueError(classification: String, message: String) = enqueueJson(
        """{"errors":[{"message":"$message","extensions":{"classification":"$classification"}}],"data":null}"""
    )
}
