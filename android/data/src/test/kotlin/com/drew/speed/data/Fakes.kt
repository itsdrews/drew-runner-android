package com.drew.speed.data

import com.drew.speed.data.session.SessionStorage
import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.repository.HealthAvailability
import com.drew.speed.domain.repository.HealthRepository
import java.time.LocalDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeSessionStorage(initial: String? = null) : SessionStorage {
    private val state = MutableStateFlow(initial)
    override val token: StateFlow<String?> = state

    override suspend fun currentToken(): String? = state.value

    override suspend fun save(token: String) {
        state.value = token
    }

    override suspend fun clear() {
        state.value = null
    }
}

class FakeHealthRepository(var failWrites: Boolean = false) : HealthRepository {
    val published = mutableListOf<Workout>()
    val removed = mutableListOf<String>()

    override fun availability() = HealthAvailability.AVAILABLE

    override suspend fun hasReadPermissions() = true

    override suspend fun completedRuns(from: LocalDateTime, to: LocalDateTime): Result<List<CompletedRun>> =
        Result.success(emptyList())

    override suspend fun publishPlanned(workout: Workout): Result<Unit> {
        if (failWrites) throw IllegalStateException("Health Connect indisponível")
        published += workout
        return Result.success(Unit)
    }

    override suspend fun removePlanned(workoutId: String): Result<Unit> {
        if (failWrites) throw IllegalStateException("Health Connect indisponível")
        removed += workoutId
        return Result.success(Unit)
    }
}
