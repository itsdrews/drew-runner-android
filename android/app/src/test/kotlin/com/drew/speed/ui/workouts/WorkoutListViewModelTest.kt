package com.drew.speed.ui.workouts

import app.cash.turbine.test
import com.drew.speed.R
import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.DomainError
import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.repository.HealthAvailability
import com.drew.speed.ui.FIXED_CLOCK
import com.drew.speed.ui.FakeHealthRepository
import com.drew.speed.ui.FakeWorkoutRepository
import com.drew.speed.ui.MainDispatcherExtension
import com.drew.speed.ui.NOW
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.failure
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutListViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val tomorrow = Workout("a", "Intervalado", NOW.plusDays(1), 8.0, 45)
    private val nextWeek = Workout("b", "Longão", NOW.plusDays(7), 15.0, 90)
    private val yesterday = Workout("c", "Regenerativo", NOW.minusDays(1).withHour(6), 5.0, 30)
    private val lastWeek = Workout("d", "Tiros", NOW.minusDays(7), 6.0, 40)

    private val workouts = FakeWorkoutRepository().apply { remote = listOf(nextWeek, yesterday, tomorrow, lastWeek) }
    private val health = FakeHealthRepository()

    private fun TestScope.viewModel(): WorkoutListViewModel =
        WorkoutListViewModel(workouts, health, FIXED_CLOCK).also { vm ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        }

    @Test
    fun `separa proximos (do mais perto ao mais longe) e anteriores (do mais recente ao mais antigo)`() = runTest {
        val state = viewModel().state.value

        assertEquals(listOf("a", "b"), state.upcoming.map { it.workout.id })
        assertEquals(listOf("c", "d"), state.past.map { it.workout.id })
        assertFalse(state.isLoading)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `lista vazia`() = runTest {
        workouts.remote = emptyList()
        assertTrue(viewModel().state.value.isEmpty)
    }

    @Test
    fun `puxar para atualizar busca de novo`() = runTest {
        val vm = viewModel()
        vm.onRefresh()
        assertEquals(2, workouts.refreshCount)
        assertFalse(vm.state.value.isRefreshing)
    }

    @Test
    fun `erro ao carregar vai para o snackbar`() = runTest {
        workouts.refreshResult = failure(DomainError.Network)
        val vm = viewModel()
        vm.messages.test {
            assertEquals(UiText.Res(R.string.error_network), awaitItem())
        }
    }

    @Test
    fun `sessao expirada nao mostra snackbar (a navegacao cuida)`() = runTest {
        workouts.refreshResult = failure(DomainError.Unauthorized(null))
        val vm = viewModel()
        vm.messages.test { expectNoEvents() }
    }

    @Test
    fun `sem permissao do Health Connect mostra o convite, e da para dispensar`() = runTest {
        val vm = viewModel()
        assertEquals(HealthBanner.CONNECT, vm.state.value.healthBanner)

        vm.onDismissHealthBanner()

        assertEquals(HealthBanner.HIDDEN, vm.state.value.healthBanner)
    }

    @Test
    fun `Health Connect desatualizado pede atualizacao, e sem suporte nao mostra nada`() = runTest {
        health.availability = HealthAvailability.NEEDS_UPDATE
        assertEquals(HealthBanner.UPDATE, viewModel().state.value.healthBanner)

        health.availability = HealthAvailability.NOT_SUPPORTED
        assertEquals(HealthBanner.HIDDEN, viewModel().state.value.healthBanner)
    }

    @Test
    fun `com permissao marca os treinos passados que tem corrida no mesmo dia`() = runTest {
        health.permitted = true
        val run =
            CompletedRun(yesterday.dateTime.plusMinutes(10), yesterday.dateTime.plusMinutes(42), 5.3, "com.mi.health")
        health.runs = listOf(run)

        val state = viewModel().state.value

        assertEquals(HealthBanner.HIDDEN, state.healthBanner)
        assertEquals(run, state.past.first { it.workout.id == "c" }.completedRun)
        assertNull(state.past.first { it.workout.id == "d" }.completedRun)
        // Busca desde o início do dia do treino passado mais antigo até agora.
        assertEquals(lastWeek.dateTime.toLocalDate().atStartOfDay() to NOW, health.lastRange)
    }

    @Test
    fun `permissao concedida depois do convite carrega as corridas`() = runTest {
        val vm = viewModel()
        health.permitted = true
        health.runs = listOf(CompletedRun(yesterday.dateTime, yesterday.dateTime.plusMinutes(30), null, null))

        vm.onHealthPermissionsResult()

        assertEquals(HealthBanner.HIDDEN, vm.state.value.healthBanner)
        assertTrue(vm.state.value.past.first().completedRun != null)
    }

    @Test
    fun `permissao negada avisa no snackbar`() = runTest {
        val vm = viewModel()
        vm.messages.test {
            vm.onHealthPermissionsResult()
            assertEquals(UiText.Res(R.string.health_permissions_denied), awaitItem())
        }
    }
}
