package com.drew.speed.ui.form

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.drew.speed.R
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.model.WorkoutDraft
import com.drew.speed.domain.validation.WorkoutField
import com.drew.speed.domain.validation.WorkoutFieldError
import com.drew.speed.ui.FIXED_CLOCK
import com.drew.speed.ui.FakeWorkoutRepository
import com.drew.speed.ui.MainDispatcherExtension
import com.drew.speed.ui.NOW
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.failure
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class WorkoutFormViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val existing = Workout("42", "Intervalado", NOW.plusDays(2).withHour(6).withMinute(30), 8.5, 45)
    private val workouts = FakeWorkoutRepository(listOf(existing))

    private fun create() = WorkoutFormViewModel(workouts, FIXED_CLOCK, SavedStateHandle())

    private fun edit(id: String = "42") =
        WorkoutFormViewModel(workouts, FIXED_CLOCK, SavedStateHandle(mapOf("id" to id)))

    private fun WorkoutFormViewModel.fillValid() {
        onTitleChange("Longão")
        onDistanceChange("12,5")
        onDurationChange("70")
    }

    @Test
    fun `criacao sugere hoje na proxima hora cheia e nao mostra erros antes de mexer`() {
        val state = create().state.value

        assertFalse(state.isEdit)
        assertEquals(NOW.toLocalDate(), state.date)
        assertEquals(LocalTime.of(11, 0), state.time)
        assertFalse(state.canSubmit)
        assertNull(state.visibleError(WorkoutField.TITLE))
    }

    @Test
    fun `agendar envia o rascunho validado e fecha a tela`() = runTest {
        val vm = create()
        vm.fillValid()
        assertTrue(vm.state.value.canSubmit)

        vm.events.test {
            vm.submit()
            assertEquals(WorkoutFormEvent.Done, awaitItem())
        }
        assertEquals(WorkoutDraft("Longão", NOW.withHour(11), 12.5, 70), workouts.scheduled.single())
    }

    @Test
    fun `erros aparecem quando o campo e editado`() {
        val vm = create()
        vm.onTitleChange("ab")
        vm.onDistanceChange("0,05")
        vm.onDurationChange("0")

        val state = vm.state.value
        assertEquals(WorkoutFieldError.TITLE_TOO_SHORT, state.visibleError(WorkoutField.TITLE))
        assertEquals(WorkoutFieldError.DISTANCE_TOO_SMALL, state.visibleError(WorkoutField.DISTANCE))
        assertEquals(WorkoutFieldError.DURATION_TOO_SMALL, state.visibleError(WorkoutField.DURATION))
    }

    @Test
    fun `data no passado e recusada`() {
        val vm = create()
        vm.fillValid()
        vm.onDateChange(NOW.toLocalDate())
        vm.onTimeChange(LocalTime.of(9, 0))

        assertEquals(WorkoutFieldError.DATE_IN_PAST, vm.state.value.visibleError(WorkoutField.DATE))
        assertFalse(vm.state.value.canSubmit)
    }

    @Test
    fun `campos numericos so aceitam numeros`() {
        val vm = create()
        vm.onDistanceChange("12a,5km")
        vm.onDurationChange("7-0 min")
        assertEquals("12,5", vm.state.value.distance)
        assertEquals("70", vm.state.value.duration)
    }

    @Test
    fun `edicao preenche o formulario com o treino`() {
        val state = edit().state.value

        assertTrue(state.isEdit)
        assertEquals("Intervalado", state.title)
        assertEquals(existing.dateTime.toLocalDate(), state.date)
        assertEquals(LocalTime.of(6, 30), state.time)
        assertEquals("8,5", state.distance)
        assertEquals("45", state.duration)
        assertTrue(state.canSubmit)
    }

    @Test
    fun `edicao valida igual a criacao`() {
        val vm = edit()
        vm.onDistanceChange("0")
        assertFalse(vm.state.value.canSubmit)
    }

    @Test
    fun `atualizar chama update com o id`() = runTest {
        val vm = edit()
        vm.onTitleChange("Intervalado 10x400")

        vm.events.test {
            vm.submit()
            assertEquals(WorkoutFormEvent.Done, awaitItem())
        }
        assertEquals("42", workouts.updated.single().first)
        assertEquals("Intervalado 10x400", workouts.updated.single().second.title)
    }

    @Test
    fun `excluir pede confirmacao antes`() = runTest {
        val vm = edit()
        vm.onDeleteClick()
        assertTrue(vm.state.value.showDeleteConfirm)
        assertTrue(workouts.deleted.isEmpty())

        vm.onDeleteDismiss()
        assertFalse(vm.state.value.showDeleteConfirm)

        vm.onDeleteClick()
        vm.events.test {
            vm.onDeleteConfirm()
            assertEquals(WorkoutFormEvent.Done, awaitItem())
        }
        assertEquals(listOf("42"), workouts.deleted)
    }

    @Test
    fun `erro do servidor fica na tela`() = runTest {
        workouts.writeResult = failure(DomainError.InvalidData("A data do treino não pode ser no passado."))
        val vm = edit()

        vm.events.test {
            vm.submit()
            assertEquals(WorkoutFormEvent.Message(UiText.Raw("A data do treino não pode ser no passado.")), awaitItem())
        }
        assertFalse(vm.state.value.isSaving)
    }

    @Test
    fun `treino que nao esta em memoria e buscado de novo`() {
        val empty = FakeWorkoutRepository().apply { remote = listOf(existing) }
        val vm = WorkoutFormViewModel(empty, FIXED_CLOCK, SavedStateHandle(mapOf("id" to "42")))

        assertEquals(1, empty.refreshCount)
        assertEquals("Intervalado", vm.state.value.title)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun `treino inexistente avisa e fecha`() = runTest {
        val vm = edit(id = "999")
        vm.events.test {
            assertEquals(WorkoutFormEvent.Message(UiText.Res(R.string.error_not_found)), awaitItem())
            assertEquals(WorkoutFormEvent.Done, awaitItem())
        }
    }

    @Test
    fun `datas do seletor viram LocalDate`() {
        val vm = create()
        vm.onDateChange(LocalDate.of(2026, 12, 25))
        assertEquals(LocalDate.of(2026, 12, 25), vm.state.value.date)
    }
}
