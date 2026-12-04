package com.drew.speed.domain.repository

import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.Workout
import java.time.LocalDateTime

enum class HealthAvailability { AVAILABLE, NEEDS_UPDATE, NOT_SUPPORTED }

/** Integração com a plataforma de saúde do aparelho (Health Connect no Android). */
interface HealthRepository {
    fun availability(): HealthAvailability

    suspend fun hasReadPermissions(): Boolean

    /** Corridas registradas entre [from] e [to] (hora local). */
    suspend fun completedRuns(from: LocalDateTime, to: LocalDateTime): Result<List<CompletedRun>>

    /** Publica o treino como sessão planejada. Não faz nada se o aparelho não suportar ou faltar permissão. */
    suspend fun publishPlanned(workout: Workout): Result<Unit>

    suspend fun removePlanned(workoutId: String): Result<Unit>
}
