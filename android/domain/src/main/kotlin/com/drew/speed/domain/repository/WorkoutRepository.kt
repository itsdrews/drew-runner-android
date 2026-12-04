package com.drew.speed.domain.repository

import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.model.WorkoutDraft
import kotlinx.coroutines.flow.Flow

interface WorkoutRepository {
    /** Último estado conhecido da lista, atualizado por [refresh] e depois de cada escrita. */
    val workouts: Flow<List<Workout>>

    suspend fun refresh(): Result<Unit>

    fun find(id: String): Workout?

    suspend fun schedule(draft: WorkoutDraft): Result<Workout>

    suspend fun update(id: String, draft: WorkoutDraft): Result<Workout>

    suspend fun delete(id: String): Result<Unit>
}
