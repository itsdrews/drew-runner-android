package com.drew.speed.ui

import com.drew.speed.navigation.LoginRoute
import com.drew.speed.navigation.WorkoutFormRoute
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.serializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Os ViewModels leem os argumentos pelo nome: este teste quebra se alguém renomear a propriedade da rota. */
class RoutesTest {
    @Test
    fun `nomes dos argumentos batem com as rotas`() {
        assertEquals(listOf(WorkoutFormRoute.ARG_ID), serializer<WorkoutFormRoute>().descriptor.elementNames.toList())
        assertEquals(listOf(LoginRoute.ARG_SESSION_EXPIRED), serializer<LoginRoute>().descriptor.elementNames.toList())
    }
}
