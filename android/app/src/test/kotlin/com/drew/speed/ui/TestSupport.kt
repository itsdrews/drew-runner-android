package com.drew.speed.ui

import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.DomainException
import com.drew.speed.domain.model.User
import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.model.WorkoutDraft
import com.drew.speed.domain.repository.AuthRepository
import com.drew.speed.domain.repository.HealthAvailability
import com.drew.speed.domain.repository.HealthRepository
import com.drew.speed.domain.repository.WorkoutRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext

/** Agora fixo dos testes: 4 dez. 2026, 10:00. */
val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 4, 10, 0)
val FIXED_CLOCK: Clock = Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC)

fun failure(error: DomainError): Result<Nothing> = Result.failure(DomainException(error))

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherExtension :
    BeforeEachCallback,
    AfterEachCallback {
    override fun beforeEach(context: ExtensionContext?) = Dispatchers.setMain(UnconfinedTestDispatcher())

    override fun afterEach(context: ExtensionContext?) = Dispatchers.resetMain()
}

class FakeAuthRepository : AuthRepository {
    val token = MutableStateFlow<String?>(null)
    override val isLoggedIn = token.map { it != null }

    var nextResult: Result<User> = Result.success(User("1", "Drew", "drew@speed.com"))

    /** Quando definido, a chamada fica pendurada até ser completado (para ver o estado de carregamento). */
    var gate: CompletableDeferred<Unit>? = null
    val calls = mutableListOf<List<String>>()

    override suspend fun login(email: String, password: String): Result<User> = respond(listOf(email, password))

    override suspend fun register(name: String, email: String, password: String): Result<User> =
        respond(listOf(name, email, password))

    private suspend fun respond(args: List<String>): Result<User> {
        calls += args
        gate?.await()
        return nextResult.onSuccess { token.value = "jwt" }
    }

    override suspend fun logout() {
        token.value = null
    }
}

class FakeWorkoutRepository(initial: List<Workout> = emptyList()) : WorkoutRepository {
    private val state = MutableStateFlow(initial)
    override val workouts: StateFlow<List<Workout>> = state

    /** Lista que o "servidor" devolve no próximo refresh. */
    var remote: List<Workout> = initial
    var refreshResult: Result<Unit> = Result.success(Unit)
    var writeResult: Result<Unit> = Result.success(Unit)
    var refreshCount = 0
    val scheduled = mutableListOf<WorkoutDraft>()
    val updated = mutableListOf<Pair<String, WorkoutDraft>>()
    val deleted = mutableListOf<String>()

    override suspend fun refresh(): Result<Unit> {
        refreshCount++
        if (refreshResult.isSuccess) state.value = remote
        return refreshResult
    }

    override fun find(id: String): Workout? = state.value.firstOrNull { it.id == id }

    override suspend fun schedule(draft: WorkoutDraft): Result<Workout> {
        scheduled += draft
        return writeResult.map {
            Workout("new", draft.title, draft.dateTime, draft.distanceInKm, draft.durationInMinutes)
        }
    }

    override suspend fun update(id: String, draft: WorkoutDraft): Result<Workout> {
        updated += id to draft
        return writeResult.map { Workout(id, draft.title, draft.dateTime, draft.distanceInKm, draft.durationInMinutes) }
    }

    override suspend fun delete(id: String): Result<Unit> {
        deleted += id
        return writeResult
    }
}

class FakeHealthRepository(
    var availability: HealthAvailability = HealthAvailability.AVAILABLE,
    var permitted: Boolean = false,
    var runs: List<CompletedRun> = emptyList()
) : HealthRepository {
    var lastRange: Pair<LocalDateTime, LocalDateTime>? = null

    override fun availability() = availability

    override suspend fun hasReadPermissions() = permitted

    override suspend fun completedRuns(from: LocalDateTime, to: LocalDateTime): Result<List<CompletedRun>> {
        lastRange = from to to
        return Result.success(runs)
    }

    override suspend fun publishPlanned(workout: Workout) = Result.success(Unit)

    override suspend fun removePlanned(workoutId: String) = Result.success(Unit)
}
