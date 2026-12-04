package com.drew.speed.ui.common

import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val PtBr: Locale = Locale.forLanguageTag("pt-BR")

private val CardDate: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM, HH:mm", PtBr)
private val FieldDate: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", PtBr)
private val FieldTime: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", PtBr)

/** `10 dez., 06:30`: o valor recebido do backend, sem conversão de fuso. */
fun LocalDateTime.formatCard(): String = format(CardDate)

fun java.time.LocalDate.formatField(): String = format(FieldDate)

fun java.time.LocalTime.formatField(): String = format(FieldTime)

/** `5,2` — no máximo duas casas, vírgula decimal. */
fun Double.formatKm(): String = NumberFormat.getNumberInstance(PtBr).apply {
    minimumFractionDigits = 0
    maximumFractionDigits = 2
}.format(this)
