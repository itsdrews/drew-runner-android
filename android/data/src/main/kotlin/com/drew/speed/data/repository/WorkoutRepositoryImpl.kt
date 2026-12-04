package com.drew.speed.data.repository

import com.apollographql.apollo.ApolloClient
import com.drew.speed.data.graphql.DeleteWorkoutMutation
import com.drew.speed.data.graphql.ScheduleWorkoutMutation
import com.drew.speed.data.graphql.UpdateWorkoutMutation
import com.drew.speed.data.graphql.WorkoutsQuery
import com.drew.speed.data.graphql.fragment.WorkoutFields
import com.drew.speed.data.graphql.type.WorkoutInput
import com.drew.speed.data.network.toResult
import com.drew.speed.data.session.SessionStorage
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.DomainException
import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.model.WorkoutDraft
import com.drew.speed.domain.repository.HealthRepository
import com.drew.speed.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkoutRepositoryImpl @Inject constructor(
    private val apollo: ApolloClient,
    private val session: SessionStorage,
    private val health: HealthRepository,
) : WorkoutRepository {

    /** Lista em memória, marcada com o token que a buscou: outra sessão nunca vê os treinos da anterior. */
    private data class Snapshot(val token: String?, val items: List<Workout>)

    private val cache = MutableStateFlow(Snapshot(null, emptyList()))

    override val workouts: Flow<List<Workout>> =
        combine(cache, session.token) { snapshot, token ->
            if (token != null && snapshot.token == token) snapshot.items else emptyList()
        }

    override suspend fun refresh(): Result<Unit> {
        val token = session.currentToken()
        return apollo.query(WorkoutsQuery())
            .execute()
            .toResult { data -> data.workouts.orEmpty().mapNotNull { it?.workoutFields?.toDomain() } }
            .onSuccess { cache.value = Snapshot(token, it.sortedBy(Workout::dateTime)) }
            .map { }
            .expireSessionOnUnauthorized()
    }

    override fun find(id: String): Workout? = cache.value.items.firstOrNull { it.id == id }

    override suspend fun schedule(draft: WorkoutDraft): Result<Workout> = apollo
        .mutation(ScheduleWorkoutMutation(draft.toInput()))
        .execute()
        .toResult { it.scheduleWorkout?.workoutFields?.toDomain() }
        .afterWrite { health.publishPlanned(it) }

    override suspend fun update(id: String, draft: WorkoutDraft): Result<Workout> = apollo
        .mutation(UpdateWorkoutMutation(id, draft.toInput()))
        .execute()
        .toResult { it.updateWorkout?.workoutFields?.toDomain() }
        .afterWrite { health.publishPlanned(it) }

    override suspend fun delete(id: String): Result<Unit> = apollo
        .mutation(DeleteWorkoutMutation(id))
        .execute()
        .toResult { data -> data.deleteWorkout?.takeIf { it } }
        .map { }
        .afterWrite { health.removePlanned(id) }

    /** Depois de uma escrita, recarrega a lista (como o `refetchQueries` do Angular) e sincroniza a saúde. */
    private suspend fun <T> Result<T>.afterWrite(sync: suspend (T) -> Unit): Result<T> {
        val result = expireSessionOnUnauthorized()
        result.onSuccess {
            runCatching { sync(it) } // falha no Health Connect não desfaz o treino salvo
            refresh()
        }
        return result
    }

    private suspend fun <T> Result<T>.expireSessionOnUnauthorized(): Result<T> {
        val error = (exceptionOrNull() as? DomainException)?.error
        if (error is DomainError.Unauthorized) {
            session.clear()
        }
        return this
    }

    private fun WorkoutDraft.toInput() = WorkoutInput(
        title = title,
        dateTime = dateTime.format(ISO_LOCAL),
        distanceInKm = distanceInKm,
        durationInMinutes = durationInMinutes,
    )

    private fun WorkoutFields.toDomain(): Workout? {
        return Workout(
            id = id ?: return null,
            title = title.orEmpty(),
            dateTime = dateTime?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: return null,
            distanceInKm = distanceInKm ?: 0.0,
            durationInMinutes = durationInMinutes ?: 0,
        )
    }

    private companion object {
        /** `2026-12-10T06:30:00`: ISO-8601 sem fuso, como o `LocalDateTime` do backend. */
        val ISO_LOCAL: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
    }
}
