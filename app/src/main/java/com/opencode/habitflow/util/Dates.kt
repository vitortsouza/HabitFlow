package com.opencode.habitflow.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBr = Locale("pt", "BR")

fun LocalDate.fullLabel(): String {
    val raw = format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBr))
    return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(ptBr) else it.toString() }
}

fun LocalDate.shortLabel(): String =
    format(DateTimeFormatter.ofPattern("d MMM", ptBr))

fun LocalDate.dayNumber(): String = dayOfMonth.toString()

fun LocalDate.iso(): String = toString()

fun LocalDate.initials(): String = when (dayOfWeek.value) {
    1 -> "S"
    2 -> "T"
    3 -> "Q"
    4 -> "Q"
    5 -> "S"
    6 -> "S"
    else -> "D"
}

fun greetingForHour(hour: Int): String = when {
    hour < 12 -> "Bom dia"
    hour < 18 -> "Boa tarde"
    else -> "Boa noite"
}

fun formatTime(hour: Int, minute: Int): String = String.format(ptBr, "%02d:%02d", hour, minute)
