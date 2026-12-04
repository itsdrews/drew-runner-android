package com.drew.speed.domain.usecase

import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.Workout
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WorkoutTimelineTest {
    private val now = LocalDateTime.of(2026, 12, 3, 12, 0)

    private fun workout(id: String, dateTime: LocalDateTime) = Workout(id, "Treino $id", dateTime, 5.0, 30)

    @Test
    fun `proximos em ordem cronologica e anteriores do mais recente ao mais antigo`() {
        val timeline = WorkoutTimeline.of(
            listOf(
                workout("c", now.plusDays(5)),
                workout("a", now.minusDays(10)),
                workout("b", now.plusHours(1)),
                workout("d", now.minusDays(1))
            ),
            now
        )

        assertEquals(listOf("b", "c"), timeline.upcoming.map { it.id })
        assertEquals(listOf("d", "a"), timeline.past.map { it.id })
    }

    @Test
    fun `associa a corrida do mesmo dia mais proxima do horario`() {
        val planned = workout("1", LocalDateTime.of(2026, 12, 1, 6, 30))
        val early =
            CompletedRun(LocalDateTime.of(2026, 12, 1, 6, 40), LocalDateTime.of(2026, 12, 1, 7, 20), 8.0, "Mi Fitness")
        val late = CompletedRun(LocalDateTime.of(2026, 12, 1, 19, 0), LocalDateTime.of(2026, 12, 1, 19, 30), 5.0, null)
        val otherDay =
            CompletedRun(LocalDateTime.of(2026, 12, 2, 6, 30), LocalDateTime.of(2026, 12, 2, 7, 0), 5.0, null)

        val result = MatchCompletedRuns(listOf(planned), listOf(late, otherDay, early))

        assertEquals(early, result["1"])
        assertEquals(40, early.durationInMinutes)
    }

    @Test
    fun `sem corrida no dia nao associa nada`() {
        val planned = workout("1", LocalDateTime.of(2026, 12, 1, 6, 30))
        val otherDay =
            CompletedRun(LocalDateTime.of(2026, 11, 30, 6, 30), LocalDateTime.of(2026, 11, 30, 7, 0), 5.0, null)

        assertNull(MatchCompletedRuns(listOf(planned), listOf(otherDay))["1"])
    }
}
