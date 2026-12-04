package com.drew.speed.domain.validation

import com.drew.speed.domain.model.WorkoutDraft
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class WorkoutField { TITLE, DATE, TIME, DISTANCE, DURATION }

enum class WorkoutFieldError {
    TITLE_TOO_SHORT,
    DATE_REQUIRED,
    TIME_REQUIRED,
    DATE_IN_PAST,
    DISTANCE_INVALID,
    DISTANCE_TOO_SMALL,
    DURATION_INVALID,
    DURATION_TOO_SMALL,
}

sealed interface WorkoutValidation {
    data class Valid(val draft: WorkoutDraft) : WorkoutValidation

    data class Invalid(val errors: Map<WorkoutField, WorkoutFieldError>) : WorkoutValidation
}

/**
 * Regras do formulário de treino. Valem igualmente para criação e edição
 * (o backend antigo pulava as validações na edição; aqui não).
 */
object WorkoutValidator {
    const val MIN_TITLE_LENGTH = 3
    const val MIN_DISTANCE_KM = 0.1
    const val MIN_DURATION_MIN = 1

    fun parseDistance(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    fun parseDuration(text: String): Int? = text.trim().toIntOrNull()

    fun validate(
        title: String,
        date: LocalDate?,
        time: LocalTime?,
        distanceText: String,
        durationText: String,
        now: LocalDateTime,
    ): WorkoutValidation {
        val errors = linkedMapOf<WorkoutField, WorkoutFieldError>()

        if (title.trim().length < MIN_TITLE_LENGTH) {
            errors[WorkoutField.TITLE] = WorkoutFieldError.TITLE_TOO_SHORT
        }

        if (date == null) errors[WorkoutField.DATE] = WorkoutFieldError.DATE_REQUIRED
        if (time == null) errors[WorkoutField.TIME] = WorkoutFieldError.TIME_REQUIRED
        val dateTime = if (date != null && time != null) LocalDateTime.of(date, time) else null
        if (dateTime != null && dateTime.isBefore(now)) {
            errors[WorkoutField.DATE] = WorkoutFieldError.DATE_IN_PAST
        }

        val distance = parseDistance(distanceText)
        when {
            distance == null || distance.isNaN() || distance.isInfinite() ->
                errors[WorkoutField.DISTANCE] = WorkoutFieldError.DISTANCE_INVALID
            distance < MIN_DISTANCE_KM -> errors[WorkoutField.DISTANCE] = WorkoutFieldError.DISTANCE_TOO_SMALL
        }

        val duration = parseDuration(durationText)
        when {
            duration == null -> errors[WorkoutField.DURATION] = WorkoutFieldError.DURATION_INVALID
            duration < MIN_DURATION_MIN -> errors[WorkoutField.DURATION] = WorkoutFieldError.DURATION_TOO_SMALL
        }

        if (errors.isNotEmpty()) return WorkoutValidation.Invalid(errors)

        return WorkoutValidation.Valid(
            WorkoutDraft(
                title = title.trim(),
                dateTime = dateTime!!.withSecond(0).withNano(0),
                distanceInKm = distance!!,
                durationInMinutes = duration!!,
            ),
        )
    }
}
