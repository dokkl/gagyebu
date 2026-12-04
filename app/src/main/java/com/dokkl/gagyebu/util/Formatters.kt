package com.dokkl.gagyebu.util

import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val numberFormat: NumberFormat = NumberFormat.getNumberInstance(Locale.KOREA)

fun formatWon(amount: Long): String = numberFormat.format(amount) + "원"

fun formatYearMonth(ym: YearMonth): String = "${ym.year}년 ${ym.monthValue}월"

private val dayFormatter = DateTimeFormatter.ofPattern("M월 d일")

fun formatDayHeader(date: LocalDate): String =
    "${date.format(dayFormatter)} (${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN)})"
