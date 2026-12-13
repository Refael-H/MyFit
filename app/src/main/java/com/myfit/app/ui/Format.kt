package com.myfit.app.ui

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

fun fmtKg(w: Float): String = if (w % 1f == 0f) w.toInt().toString() else String.format(Locale.US, "%.1f", w)

fun fmt1(x: Float): String = String.format(Locale.US, "%.1f", x)

fun fmtRest(sec: Int): String = String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)

fun fmtTime(minuteOfDay: Int): String = String.format(Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)

fun dayName(dayOfWeek: Int): String = DayOfWeek.of(dayOfWeek).getDisplayName(TextStyle.FULL, Locale.getDefault())

fun dayShort(dayOfWeek: Int): String = DayOfWeek.of(dayOfWeek).getDisplayName(TextStyle.SHORT, Locale.getDefault())

private val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM")
private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM")

fun fmtDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(dateFmt)

fun fmtShortDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(shortDateFmt)

fun epochDayOf(millis: Long): Long = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

/** Parses "72,5" or "72.5". */
fun parseNum(text: String): Float? = text.trim().replace(',', '.').toFloatOrNull()
