package com.knarrstudio.familypettracker.util

import android.text.format.DateUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun quartersLabel(q: Int): String = when (q) {
    -1 -> "?"
    0 -> "None"
    1 -> "¼"
    2 -> "½"
    3 -> "¾"
    else -> "All"
}

fun eatenLabel(q: Int): String = when (q) {
    -1 -> "bowl not checked yet"
    0 -> "didn't eat"
    4 -> "ate it all"
    else -> "ate ${quartersLabel(q)}"
}

private val dateTimeFmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
private val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

fun formatDateTime(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(dateTimeFmt)

fun formatTime(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(timeFmt)

fun relativeTime(ms: Long, now: Long = System.currentTimeMillis()): String =
    DateUtils.getRelativeTimeSpanString(ms, now, DateUtils.MINUTE_IN_MILLIS).toString()
