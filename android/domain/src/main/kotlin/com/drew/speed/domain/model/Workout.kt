package com.drew.speed.domain.model

import java.time.LocalDateTime

/** Treino agendado. [dateTime] é hora local, sem fuso, como o backend (`LocalDateTime`). */
data class Workout(
    val id: String,
    val title: String,
    val dateTime: LocalDateTime,
    val distanceInKm: Double,
    val durationInMinutes: Int,
) {
    fun isPast(now: LocalDateTime): Boolean = dateTime.isBefore(now)
}

/** Dados de um treino ainda não salvo (criação ou edição), já validados. */
data class WorkoutDraft(
    val title: String,
    val dateTime: LocalDateTime,
    val distanceInKm: Double,
    val durationInMinutes: Int,
)
