package com.drew.speed.ui.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drew.speed.R
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.model.domainError
import com.drew.speed.domain.repository.WorkoutRepository
import com.drew.speed.domain.validation.WorkoutField
import com.drew.speed.domain.validation.WorkoutFieldError
import com.drew.speed.domain.validation.WorkoutValidation
import com.drew.speed.domain.validation.WorkoutValidator
import com.drew.speed.navigation.WorkoutFormRoute
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.common.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WorkoutFormUiState(
    val isEdit: Boolean = false,
    val title: String = "",
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val distance: String = "",
    val duration: String = "",
    /** Erros de todos os campos; a tela só mostra os de [touched] (ou todos, depois de tentar salvar). */
    val errors: Map<WorkoutField, WorkoutFieldError> = emptyMap(),
    val touched: Set<WorkoutField> = emptySet(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val showDeleteConfirm: Boolean = false
) {
    val isBusy: Boolean get() = isLoading || isSaving || isDeleting
    val canSubmit: Boolean get() = !isBusy && errors.isEmpty()

    fun visibleError(field: WorkoutField): WorkoutFieldError? = errors[field]?.takeIf { field in touched }
}

sealed interface WorkoutFormEvent {
    /** Salvou ou excluiu: a lista já foi recarregada pelo repositório, basta voltar. */
    data object Done : WorkoutFormEvent

    data class Message(val text: UiText) : WorkoutFormEvent
}

@HiltViewModel
class WorkoutFormViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    private val clock: Clock,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val workoutId: String? = savedStateHandle[WorkoutFormRoute.ARG_ID]

    private val _state = MutableStateFlow(WorkoutFormUiState(isEdit = workoutId != null))
    val state: StateFlow<WorkoutFormUiState> = _state.asStateFlow()

    private val _events = Channel<WorkoutFormEvent>(Channel.BUFFERED)
    val events: Flow<WorkoutFormEvent> = _events.receiveAsFlow()

    init {
        if (workoutId == null) {
            // Sugestão: hoje, na próxima hora cheia.
            val next = LocalDateTime.now(clock).truncatedTo(ChronoUnit.HOURS).plusHours(1)
            _state.update { revalidate(it.copy(date = next.toLocalDate(), time = next.toLocalTime())) }
        } else {
            loadForEdit(workoutId)
        }
    }

    private fun loadForEdit(id: String) {
        val cached = workouts.find(id)
        if (cached != null) {
            fill(cached)
            return
        }
        // Depois de o processo ser recriado a lista em memória está vazia: buscamos de novo.
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            workouts.refresh()
            val workout = workouts.find(id)
            if (workout == null) {
                _events.send(WorkoutFormEvent.Message(UiText.Res(R.string.error_not_found)))
                _events.send(WorkoutFormEvent.Done)
            } else {
                fill(workout)
            }
        }
    }

    private fun fill(workout: Workout) = _state.update {
        revalidate(
            it.copy(
                isLoading = false,
                title = workout.title,
                date = workout.dateTime.toLocalDate(),
                time = workout.dateTime.toLocalTime(),
                distance = workout.distanceInKm.toString().removeSuffix(".0").replace('.', ','),
                duration = workout.durationInMinutes.toString()
            )
        )
    }

    fun onTitleChange(value: String) = edit(WorkoutField.TITLE) { it.copy(title = value) }

    fun onDateChange(value: LocalDate) = edit(WorkoutField.DATE) { it.copy(date = value) }

    fun onTimeChange(value: LocalTime) = edit(WorkoutField.TIME, also = WorkoutField.DATE) { it.copy(time = value) }

    fun onDistanceChange(value: String) = edit(WorkoutField.DISTANCE) {
        it.copy(distance = value.filter { c -> c.isDigit() || c == ',' || c == '.' })
    }

    fun onDurationChange(value: String) = edit(WorkoutField.DURATION) {
        it.copy(duration = value.filter(Char::isDigit))
    }

    fun submit() {
        val current = _state.value
        if (current.isBusy) return
        val validation = validate(current)
        if (validation !is WorkoutValidation.Valid) {
            _state.update { revalidate(it.copy(touched = WorkoutField.entries.toSet())) }
            return
        }
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = if (workoutId == null) {
                workouts.schedule(validation.draft)
            } else {
                workouts.update(workoutId, validation.draft)
            }
            _state.update { it.copy(isSaving = false) }
            finish(result)
        }
    }

    fun onDeleteClick() = _state.update { if (it.isEdit && !it.isBusy) it.copy(showDeleteConfirm = true) else it }

    fun onDeleteDismiss() = _state.update { it.copy(showDeleteConfirm = false) }

    fun onDeleteConfirm() {
        val id = workoutId ?: return
        _state.update { it.copy(showDeleteConfirm = false, isDeleting = true) }
        viewModelScope.launch {
            val result = workouts.delete(id)
            _state.update { it.copy(isDeleting = false) }
            finish(result)
        }
    }

    private suspend fun finish(result: Result<*>) {
        val error = result.exceptionOrNull()?.domainError
        when {
            error == null -> _events.send(WorkoutFormEvent.Done)
            // Sessão expirada: a navegação já leva ao login.
            error is DomainError.Unauthorized -> Unit
            else -> _events.send(WorkoutFormEvent.Message(error.toUiText()))
        }
    }

    private fun edit(
        field: WorkoutField,
        also: WorkoutField? = null,
        change: (WorkoutFormUiState) -> WorkoutFormUiState
    ) = _state.update { state ->
        revalidate(change(state).copy(touched = state.touched + listOfNotNull(field, also)))
    }

    private fun validate(state: WorkoutFormUiState): WorkoutValidation = WorkoutValidator.validate(
        title = state.title,
        date = state.date,
        time = state.time,
        distanceText = state.distance,
        durationText = state.duration,
        now = LocalDateTime.now(clock)
    )

    private fun revalidate(state: WorkoutFormUiState): WorkoutFormUiState = state.copy(
        errors = (validate(state) as? WorkoutValidation.Invalid)?.errors.orEmpty()
    )
}
