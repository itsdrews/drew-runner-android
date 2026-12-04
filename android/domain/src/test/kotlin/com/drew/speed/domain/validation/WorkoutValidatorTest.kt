package com.drew.speed.domain.validation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class WorkoutValidatorTest {
    private val now = LocalDateTime.of(2026, 12, 3, 10, 0)
    private val tomorrow = LocalDate.of(2026, 12, 4)
    private val sixThirty = LocalTime.of(6, 30)

    private fun validate(
        title: String = "Longão",
        date: LocalDate? = tomorrow,
        time: LocalTime? = sixThirty,
        distance: String = "12,5",
        duration: String = "75",
    ) = WorkoutValidator.validate(title, date, time, distance, duration, now)

    @Test
    fun `dados validos geram um rascunho com decimal em virgula`() {
        val result = validate()

        assertTrue(result is WorkoutValidation.Valid)
        val draft = (result as WorkoutValidation.Valid).draft
        assertEquals(12.5, draft.distanceInKm)
        assertEquals(75, draft.durationInMinutes)
        assertEquals(LocalDateTime.of(2026, 12, 4, 6, 30), draft.dateTime)
    }

    @Test
    fun `titulo precisa de pelo menos 3 caracteres sem contar espacos`() {
        assertEquals(WorkoutFieldError.TITLE_TOO_SHORT, errorsOf(validate(title = "  ab  "))[WorkoutField.TITLE])
    }

    @Test
    fun `data no passado e rejeitada`() {
        val result = validate(date = LocalDate.of(2026, 12, 3), time = LocalTime.of(9, 59))
        assertEquals(WorkoutFieldError.DATE_IN_PAST, errorsOf(result)[WorkoutField.DATE])
    }

    @Test
    fun `data e hora sao obrigatorias`() {
        val errors = errorsOf(validate(date = null, time = null))
        assertEquals(WorkoutFieldError.DATE_REQUIRED, errors[WorkoutField.DATE])
        assertEquals(WorkoutFieldError.TIME_REQUIRED, errors[WorkoutField.TIME])
    }

    @Test
    fun `distancia minima e 0,1 km`() {
        assertEquals(WorkoutFieldError.DISTANCE_TOO_SMALL, errorsOf(validate(distance = "0,05"))[WorkoutField.DISTANCE])
        assertEquals(WorkoutFieldError.DISTANCE_INVALID, errorsOf(validate(distance = "abc"))[WorkoutField.DISTANCE])
        assertTrue(validate(distance = "0.1") is WorkoutValidation.Valid)
    }

    @Test
    fun `duracao precisa ser inteiro de pelo menos 1 minuto`() {
        assertEquals(WorkoutFieldError.DURATION_TOO_SMALL, errorsOf(validate(duration = "0"))[WorkoutField.DURATION])
        assertEquals(WorkoutFieldError.DURATION_INVALID, errorsOf(validate(duration = "10.5"))[WorkoutField.DURATION])
    }

    private fun errorsOf(result: WorkoutValidation) = (result as WorkoutValidation.Invalid).errors
}
