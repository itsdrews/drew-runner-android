package com.drew.speed.domain.usecase

import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.Workout
import java.time.LocalDateTime

/** Lista dividida em próximos treinos (do mais próximo ao mais distante) e anteriores (do mais recente ao mais antigo). */
data class WorkoutTimeline(
    val upcoming: List<Workout>,
    val past: List<Workout>,
) {
    val isEmpty: Boolean get() = upcoming.isEmpty() && past.isEmpty()

    companion object {
        fun of(workouts: List<Workout>, now: LocalDateTime): WorkoutTimeline {
            val (past, upcoming) = workouts.partition { it.isPast(now) }
            return WorkoutTimeline(
                upcoming = upcoming.sortedWith(compareBy<Workout> { it.dateTime }.thenBy { it.id }),
                past = past.sortedWith(compareByDescending<Workout> { it.dateTime }.thenBy { it.id }),
            )
        }
    }
}

/**
 * Associa cada treino passado à corrida registrada no mesmo dia que começou mais perto do horário agendado.
 * Cada corrida é usada no máximo uma vez.
 */
object MatchCompletedRuns {
    operator fun invoke(past: List<Workout>, runs: List<CompletedRun>): Map<String, CompletedRun> {
        val available = runs.toMutableList()
        val result = mutableMapOf<String, CompletedRun>()
        for (workout in past.sortedBy { it.dateTime }) {
            val best = available
                .filter { it.start.toLocalDate() == workout.dateTime.toLocalDate() }
                .minByOrNull { kotlin.math.abs(java.time.Duration.between(workout.dateTime, it.start).toMinutes()) }
                ?: continue
            result[workout.id] = best
            available.remove(best)
        }
        return result
    }
}
