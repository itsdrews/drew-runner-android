package com.drew.speed.domain.model

import java.time.LocalDateTime

/** Corrida registrada no Health Connect (por exemplo, pelo Mi Fitness ou Samsung Health). */
data class CompletedRun(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val distanceInKm: Double?,
    val sourceApp: String?,
) {
    val durationInMinutes: Int get() = java.time.Duration.between(start, end).toMinutes().toInt()
}
