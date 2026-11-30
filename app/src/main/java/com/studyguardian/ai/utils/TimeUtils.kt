package com.studyguardian.ai.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object TimeUtils {
    private val time12Formatter = DateTimeFormatter.ofPattern("hh:mm a")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM")

    fun currentEpochDay(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zoneId).toEpochDay()

    fun currentMinuteOfDay(zoneId: ZoneId = ZoneId.systemDefault()): Int {
        val now = LocalTime.now(zoneId)
        return now.hour * 60 + now.minute
    }

    fun currentDayOfWeek(zoneId: ZoneId = ZoneId.systemDefault()): Int =
        LocalDate.now(zoneId).dayOfWeek.value // 1 = Monday .. 7 = Sunday

    fun dayNameShort(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Mon"
        2 -> "Tue"
        3 -> "Wed"
        4 -> "Thu"
        5 -> "Fri"
        6 -> "Sat"
        7 -> "Sun"
        else -> "Day"
    }

    fun dayNameFull(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Monday"
        2 -> "Tuesday"
        3 -> "Wednesday"
        4 -> "Thursday"
        5 -> "Friday"
        6 -> "Saturday"
        7 -> "Sunday"
        else -> "Day"
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val time = LocalTime.of(normalized / 60, normalized % 60)
        return time.format(time12Formatter)
    }

    fun formatDurationMinutes(minutes: Int): String {
        if (minutes <= 0) return "0m"
        val hrs = minutes / 60
        val mins = minutes % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
            hrs > 0 -> "${hrs}h"
            else -> "${mins}m"
        }
    }

    fun formatSecondsTimer(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hrs = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hrs > 0) {
            String.format(java.util.Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatEpochDay(epochDay: Long): String {
        return LocalDate.ofEpochDay(epochDay).format(dateFormatter)
    }

    fun formatEpochDayShort(epochDay: Long): String {
        return LocalDate.ofEpochDay(epochDay).format(shortDateFormatter)
    }

    fun daysRemainingUntil(targetEpochDay: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long {
        val today = LocalDate.now(zoneId)
        val target = LocalDate.ofEpochDay(targetEpochDay)
        return ChronoUnit.DAYS.between(today, target)
    }

    fun formatTimestampTime(timestampMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val localTime = Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalTime()
        return localTime.format(time12Formatter)
    }

    /**
     * Computes duration in minutes supporting midnight-crossing sessions (e.g. 23:00 to 01:00 = 120 mins).
     */
    fun sessionDurationMinutes(startMinute: Int, endMinute: Int): Int {
        return if (endMinute > startMinute) {
            endMinute - startMinute
        } else if (endMinute < startMinute) {
            (1440 - startMinute) + endMinute
        } else {
            0
        }
    }

    /**
     * Checks if [minuteNow] lies inside [startMinute, endMinute), handling midnight crossing.
     */
    fun isMinuteInWindow(minuteNow: Int, startMinute: Int, endMinute: Int): Boolean {
        return if (endMinute > startMinute) {
            minuteNow in startMinute until endMinute
        } else if (endMinute < startMinute) {
            minuteNow >= startMinute || minuteNow < endMinute
        } else {
            false
        }
    }
}

object NetworkUtils {
    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
