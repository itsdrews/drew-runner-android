package com.drew.speed.data

import com.drew.speed.data.repository.WorkoutRepositoryImpl
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.WorkoutDraft
import com.drew.speed.domain.model.domainError
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class WorkoutRepositoryImplTest : MockServerTest() {

    private val health = FakeHealthRepository()
    private val repository by lazy { WorkoutRepositoryImpl(apollo, session, health) }

    private fun workout(id: String, title: String, dateTime: String, km: Double, min: Int) =
        """{"__typename":"Workout","id":"$id","title":"$title","dateTime":"$dateTime",""" +
            """"distanceInKm":$km,"durationInMinutes":$min}"""

    private val listJson = """{"data":{"workouts":[""" +
        workout("2", "Longão", "2026-12-12T06:00:00", 15.0, 90) + "," +
        workout("1", "Intervalado", "2026-12-10T06:30:00", 8.5, 45) + "]}}"

    private val draft = WorkoutDraft("Regenerativo", LocalDateTime.of(2026, 12, 11, 7, 0), 5.0, 30)

    private fun workoutJson(field: String) =
        """{"data":{"$field":""" + workout("3", "Regenerativo", "2026-12-11T07:00:00", 5.0, 30) + "}}"

    @BeforeEach
    fun login() = runTest { session.save("jwt-abc") }

    @Test
    fun `refresh manda o Bearer e guarda a lista em ordem cronologica`() = runTest {
        enqueueJson(listJson)

        repository.refresh().getOrThrow()

        val request = server.takeRequest()
        assertEquals("Bearer jwt-abc", request.headers.entries.first { it.key.equals("Authorization", true) }.value)
        val list = repository.workouts.first()
        assertEquals(listOf("1", "2"), list.map { it.id })
        assertEquals(LocalDateTime.of(2026, 12, 10, 6, 30), list.first().dateTime)
        assertEquals(8.5, list.first().distanceInKm)
        assertEquals("Intervalado", repository.find("1")?.title)
    }

    @Test
    fun `UNAUTHORIZED apaga a sessao`() = runTest {
        enqueueError("UNAUTHORIZED", "Token expirado")

        val result = repository.refresh()

        assertTrue(result.exceptionOrNull()!!.domainError is DomainError.Unauthorized)
        assertNull(session.currentToken())
    }

    @Test
    fun `lista de outra sessao nao aparece depois de trocar o token`() = runTest {
        enqueueJson(listJson)
        repository.refresh().getOrThrow()

        session.save("jwt-de-outra-pessoa")

        assertEquals(emptyList<Any>(), repository.workouts.first())
    }

    @Test
    fun `agendar envia a data sem fuso, publica no Health Connect e recarrega a lista`() = runTest {
        enqueueJson(workoutJson("scheduleWorkout"))
        enqueueJson(listJson)

        val saved = repository.schedule(draft).getOrThrow()

        assertEquals("3", saved.id)
        val mutation = server.takeRequest().body.utf8()
        assertTrue(mutation.contains("\"dateTime\":\"2026-12-11T07:00:00\""), mutation)
        server.takeRequest() // refetch da lista
        assertEquals(listOf("3"), health.published.map { it.id })
        assertEquals(2, repository.workouts.first().size)
    }

    @Test
    fun `falha no Health Connect nao desfaz o treino salvo`() = runTest {
        health.failWrites = true
        enqueueJson(workoutJson("updateWorkout"))
        enqueueJson(listJson)

        val result = repository.update("3", draft)

        assertTrue(result.isSuccess)
    }

    @Test
    fun `excluir remove a sessao planejada`() = runTest {
        enqueueJson("""{"data":{"deleteWorkout":true}}""")
        enqueueJson(listJson)

        repository.delete("1").getOrThrow()

        assertEquals(listOf("1"), health.removed)
    }

    @Test
    fun `NOT_FOUND vira NotFound`() = runTest {
        enqueueError("NOT_FOUND", "Treino não encontrado")

        val result = repository.delete("99")

        assertEquals(DomainError.NotFound("Treino não encontrado"), result.exceptionOrNull()!!.domainError)
        assertEquals("jwt-abc", session.currentToken())
    }
}
