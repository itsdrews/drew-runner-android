package com.drew.speed.ui.workouts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drew.speed.R
import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.model.domainError
import com.drew.speed.domain.repository.HealthAvailability
import com.drew.speed.domain.repository.HealthRepository
import com.drew.speed.domain.repository.WorkoutRepository
import com.drew.speed.domain.usecase.MatchCompletedRuns
import com.drew.speed.domain.usecase.WorkoutTimeline
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.common.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WorkoutItem(val workout: Workout, val completedRun: CompletedRun? = null)

enum class HealthBanner { HIDDEN, CONNECT, UPDATE }

data class WorkoutListUiState(
    val upcoming: List<WorkoutItem> = emptyList(),
    val past: List<WorkoutItem> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val healthBanner: HealthBanner = HealthBanner.HIDDEN
) {
    val isEmpty: Boolean get() = upcoming.isEmpty() && past.isEmpty()
}

@HiltViewModel
class WorkoutListViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    private val health: HealthRepository,
    private val clock: Clock
) : ViewModel() {

    private data class Flags(
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val healthBanner: HealthBanner = HealthBanner.HIDDEN,
        val runs: List<CompletedRun> = emptyList()
    )

    private val flags = MutableStateFlow(Flags())
    private var bannerDismissed = false

    private val _messages = Channel<UiText>(Channel.BUFFERED)

    /** Mensagens de erro para o snackbar. */
    val messages: Flow<UiText> = _messages.receiveAsFlow()

    val state: StateFlow<WorkoutListUiState> = combine(workouts.workouts, flags) { list, flags ->
        val timeline = WorkoutTimeline.of(list, now())
        val matches = MatchCompletedRuns(timeline.past, flags.runs)
        WorkoutListUiState(
            upcoming = timeline.upcoming.map { WorkoutItem(it) },
            past = timeline.past.map { WorkoutItem(it, matches[it.id]) },
            isLoading = flags.isLoading && list.isEmpty(),
            isRefreshing = flags.isRefreshing,
            healthBanner = flags.healthBanner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutListUiState())

    init {
        load(pullToRefresh = false)
    }

    fun onRefresh() = load(pullToRefresh = true)

    fun onHealthPermissionsResult() {
        viewModelScope.launch {
            if (!health.hasReadPermissions()) {
                _messages.send(UiText.Res(R.string.health_permissions_denied))
            }
            syncHealth()
        }
    }

    fun onDismissHealthBanner() {
        bannerDismissed = true
        flags.update { it.copy(healthBanner = HealthBanner.HIDDEN) }
    }

    private fun load(pullToRefresh: Boolean) {
        flags.update { it.copy(isRefreshing = pullToRefresh) }
        viewModelScope.launch {
            val result = workouts.refresh()
            flags.update { it.copy(isLoading = false, isRefreshing = false) }
            result.exceptionOrNull()?.domainError?.let { error ->
                // Sessão expirada: a navegação já leva ao login, não precisa de snackbar.
                if (error !is DomainError.Unauthorized) _messages.send(error.toUiText())
            }
            syncHealth()
        }
    }

    /** Busca no Health Connect as corridas do período dos treinos passados, para marcá-los como concluídos. */
    private suspend fun syncHealth() {
        val availability = runCatching { health.availability() }.getOrDefault(HealthAvailability.NOT_SUPPORTED)
        val canRead =
            availability == HealthAvailability.AVAILABLE &&
                runCatching { health.hasReadPermissions() }.getOrDefault(false)
        val banner = when {
            bannerDismissed || canRead -> HealthBanner.HIDDEN
            availability == HealthAvailability.AVAILABLE -> HealthBanner.CONNECT
            availability == HealthAvailability.NEEDS_UPDATE -> HealthBanner.UPDATE
            else -> HealthBanner.HIDDEN
        }
        flags.update { it.copy(healthBanner = banner) }
        if (!canRead) return

        val now = now()
        val oldestPast = WorkoutTimeline.of(workouts.workouts.first(), now).past.lastOrNull() ?: return
        health.completedRuns(from = oldestPast.dateTime.toLocalDate().atStartOfDay(), to = now)
            .onSuccess { runs -> flags.update { it.copy(runs = runs) } }
    }

    private fun now(): LocalDateTime = LocalDateTime.now(clock)
}
