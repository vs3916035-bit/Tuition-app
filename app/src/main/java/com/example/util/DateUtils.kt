package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.min

object DateUtils {
    private val HINDI_MONTHS = listOf(
        "जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून",
        "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"
    )

    private val HINDI_WEEKDAYS = listOf(
        "रविवार", "सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार"
    )

    private val ISO_DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val ISO_MONTH_REGEX = Regex("^[0-9]{4}-[0-9]{2}$")

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun currentMonthKey(): String = todayIso().substring(0, 7)

    fun currentYear(): Int = todayIso().substring(0, 4).toInt()

    fun isValidIsoDate(value: String): Boolean {
        if (!ISO_DATE_REGEX.matches(value)) return false
        val parts = parseDateParts(value) ?: return false
        val (y, m, d) = parts
        if (y !in 2000..2100 || m !in 1..12) return false
        return d in 1..daysInMonth(y, m)
    }

    fun isValidMonthKey(value: String): Boolean {
        if (!ISO_MONTH_REGEX.matches(value)) return false
        val y = value.substring(0, 4).toIntOrNull() ?: return false
        val m = value.substring(5, 7).toIntOrNull() ?: return false
        return y in 2000..2100 && m in 1..12
    }

    fun parseDateParts(iso: String): Triple<Int, Int, Int>? {
        if (!ISO_DATE_REGEX.matches(iso)) return null
        val y = iso.substring(0, 4).toIntOrNull() ?: return null
        val m = iso.substring(5, 7).toIntOrNull() ?: return null
        val d = iso.substring(8, 10).toIntOrNull() ?: return null
        return Triple(y, m, d)
    }

    fun parseMonthParts(monthKey: String): Pair<Int, Int>? {
        if (!ISO_MONTH_REGEX.matches(monthKey)) return null
        val y = monthKey.substring(0, 4).toIntOrNull() ?: return null
        val m = monthKey.substring(5, 7).toIntOrNull() ?: return null
        if (m !in 1..12) return null
        return Pair(y, m)
    }

    fun formatIsoDate(year: Int, month: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun formatMonthKey(year: Int, month: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun millisToIsoDateUtc(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(millis))
    }

    fun isoDateToUtcMillis(iso: String): Long? {
        val (y, m, d) = parseDateParts(iso) ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        return cal.timeInMillis
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun addDays(iso: String, deltaDays: Int): String {
        val (y, m, d) = parseDateParts(iso) ?: return iso
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d)
            add(Calendar.DAY_OF_MONTH, deltaDays)
        }
        return formatIsoDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun addMonthsClamped(year: Int, month: Int, anchorDay: Int, deltaMonths: Int): String {
        val totalMonths = (year * 12 + (month - 1)) + deltaMonths
        val newYear = totalMonths / 12
        val newMonth = (totalMonths % 12) + 1
        val clampedDay = min(anchorDay, daysInMonth(newYear, newMonth))
        return formatIsoDate(newYear, newMonth, clampedDay)
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val (y, m) = parseMonthParts(monthKey) ?: return monthKey
        val totalMonths = (y * 12 + (m - 1)) + deltaMonths
        val newYear = (totalMonths / 12).coerceIn(2000, 2100)
        val newMonth = ((totalMonths % 12) + 12) % 12 + 1
        return formatMonthKey(newYear, newMonth)
    }

    fun daysBetween(startIso: String, endIso: String): Int {
        val startMs = isoDateToUtcMillis(startIso) ?: return 0
        val endMs = isoDateToUtcMillis(endIso) ?: return 0
        return ((endMs - startMs) / 86_400_000L).toInt()
    }

    fun monthNameHindi(month: Int): String {
        return HINDI_MONTHS.getOrElse(month - 1) { "" }
    }

    fun formatHindiMonth(monthKey: String): String {
        val (y, m) = parseMonthParts(monthKey) ?: return monthKey
        return "${monthNameHindi(m)} $y"
    }

    fun formatHindiDate(iso: String): String {
        val (y, m, d) = parseDateParts(iso) ?: return iso
        return "$d ${monthNameHindi(m)} $y"
    }

    fun formatHindiDateWithWeekday(iso: String): String {
        val (y, m, d) = parseDateParts(iso) ?: return iso
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d)
        }
        val weekday = HINDI_WEEKDAYS.getOrElse(cal.get(Calendar.DAY_OF_WEEK) - 1) { "" }
        return "$weekday, $d ${monthNameHindi(m)} $y"
    }

    fun formatTimestampShort(date: Date?): String {
        if (date == null) return ""
        val cal = Calendar.getInstance().apply { time = date }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = monthNameHindi(cal.get(Calendar.MONTH) + 1)
        val year = cal.get(Calendar.YEAR)
        return "$day $month $year"
    }

    fun defaultDueDateForMonth(monthKey: String, anchorDay: Int): String {
        val (y, m) = parseMonthParts(monthKey) ?: return todayIso()
        val day = min(anchorDay.coerceIn(1, 28), daysInMonth(y, m))
        return formatIsoDate(y, m, day)
    }
}
