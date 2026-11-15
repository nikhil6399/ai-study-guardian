package com.studyguardian.ai.scheduler

import com.studyguardian.ai.data.ScheduleSessionEntity
import com.studyguardian.ai.domain.ScheduleMode
import com.studyguardian.ai.utils.TimeUtils
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class ScheduleRuntimeStatus(
    val isInStudySession: Boolean = false,
    val isInBreak: Boolean = false,
    val activeSession: ScheduleSessionEntity? = null,
    val nextStudySession: ScheduleSessionEntity? = null,
    val minutesUntilNextStudy: Int? = null,
    val upcomingBreak: ScheduleSessionEntity? = null,
    val minutesUntilNextBreak: Int? = null,
    val remainingActiveMinutes: Int = 0
)

object ScheduleEngine {

    /**
     * Resolves the effective schedule sessions for a given date considering:
     * 1) Temporary overrides for [date]
     * 2) Active schedule mode (REGULAR, WEEKEND, EXAM)
     */
    fun getEffectiveSessionsForDate(
        allSessions: List<ScheduleSessionEntity>,
        date: LocalDate,
        mode: ScheduleMode
    ): List<ScheduleSessionEntity> {
        val epochDay = date.toEpochDay()
        val dayOfWeek = date.dayOfWeek.value

        val tempOverrides = allSessions.filter {
            it.scheduleType == "TEMPORARY" && it.temporaryDateEpochDay == epochDay && it.isEnabled
        }
        if (tempOverrides.isNotEmpty()) {
            return tempOverrides.sortedBy { it.startMinuteOfDay }
        }

        val targetType = when (mode) {
            ScheduleMode.EXAM -> {
                val hasExam = allSessions.any { it.scheduleType == "EXAM" && it.dayOfWeek == dayOfWeek }
                if (hasExam) "EXAM" else "REGULAR"
            }
            ScheduleMode.WEEKEND -> {
                if (dayOfWeek >= 6) {
                    val hasWeekend = allSessions.any { it.scheduleType == "WEEKEND" && it.dayOfWeek == dayOfWeek }
                    if (hasWeekend) "WEEKEND" else "REGULAR"
                } else {
                    "REGULAR"
                }
            }
            ScheduleMode.REGULAR -> "REGULAR"
        }

        return allSessions
            .filter { it.dayOfWeek == dayOfWeek && it.scheduleType == targetType && it.isEnabled }
            .sortedBy { it.startMinuteOfDay }
    }

    /**
     * Evaluates current active session, including sessions from the previous day that crossed midnight!
     */
    fun evaluateNow(
        allSessions: List<ScheduleSessionEntity>,
        mode: ScheduleMode,
        schedulePaused: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScheduleRuntimeStatus {
        if (schedulePaused || allSessions.isEmpty()) {
            return ScheduleRuntimeStatus()
        }

        val today = LocalDate.now(zoneId)
        val yesterday = today.minusDays(1)
        val nowTime = LocalTime.now(zoneId)
        val nowMinute = nowTime.hour * 60 + nowTime.minute

        val todaySessions = getEffectiveSessionsForDate(allSessions, today, mode)
        val yesterdayMidnightCrossers = getEffectiveSessionsForDate(allSessions, yesterday, mode)
            .filter { it.endMinuteOfDay < it.startMinuteOfDay }

        // Check active session from yesterday crossing midnight into early morning today
        val activeFromYesterday = yesterdayMidnightCrossers.firstOrNull {
            nowMinute < it.endMinuteOfDay
        }
        val activeToday = todaySessions.firstOrNull {
            TimeUtils.isMinuteInWindow(nowMinute, it.startMinuteOfDay, it.endMinuteOfDay)
        }
        val active = activeFromYesterday ?: activeToday

        val remainingActive = if (active != null) {
            if (activeFromYesterday != null) {
                (active.endMinuteOfDay - nowMinute).coerceAtLeast(0)
            } else if (active.endMinuteOfDay > active.startMinuteOfDay) {
                (active.endMinuteOfDay - nowMinute).coerceAtLeast(0)
            } else {
                // Midnight crosser currently before midnight
                ((1440 - nowMinute) + active.endMinuteOfDay).coerceAtLeast(0)
            }
        } else 0

        val upcomingStudiesToday = todaySessions.filter { !it.isBreak && it.startMinuteOfDay > nowMinute }
        val nextStudy = upcomingStudiesToday.firstOrNull() ?: run {
            val tomorrow = today.plusDays(1)
            getEffectiveSessionsForDate(allSessions, tomorrow, mode).firstOrNull { !it.isBreak }
        }
        val minutesToNextStudy = nextStudy?.let {
            if (it.dayOfWeek == today.dayOfWeek.value && it.startMinuteOfDay > nowMinute) {
                it.startMinuteOfDay - nowMinute
            } else {
                (1440 - nowMinute) + it.startMinuteOfDay
            }
        }

        val upcomingBreaksToday = todaySessions.filter { it.isBreak && it.startMinuteOfDay > nowMinute }
        val nextBreak = upcomingBreaksToday.firstOrNull()
        val minutesToBreak = nextBreak?.let { it.startMinuteOfDay - nowMinute }

        return ScheduleRuntimeStatus(
            isInStudySession = active != null && !active.isBreak,
            isInBreak = active != null && active.isBreak,
            activeSession = active,
            nextStudySession = nextStudy,
            minutesUntilNextStudy = minutesToNextStudy,
            upcomingBreak = nextBreak,
            minutesUntilNextBreak = minutesToBreak,
            remainingActiveMinutes = remainingActive
        )
    }

    /**
     * Checks whether a candidate session overlaps any existing enabled session on the same day & type.
     */
    fun findOverlap(
        existing: List<ScheduleSessionEntity>,
        candidate: ScheduleSessionEntity
    ): ScheduleSessionEntity? {
        val sameBucket = existing.filter {
            it.id != candidate.id &&
                it.dayOfWeek == candidate.dayOfWeek &&
                it.scheduleType == candidate.scheduleType &&
                it.isEnabled
        }
        val candIntervals = expandIntervals(candidate.startMinuteOfDay, candidate.endMinuteOfDay)
        return sameBucket.firstOrNull { other ->
            val otherIntervals = expandIntervals(other.startMinuteOfDay, other.endMinuteOfDay)
            candIntervals.any { c ->
                otherIntervals.any { o ->
                    c.first < o.second && o.first < c.second
                }
            }
        }
    }

    private fun expandIntervals(start: Int, end: Int): List<Pair<Int, Int>> {
        return if (end > start) {
            listOf(start to end)
        } else if (end < start) {
            listOf(start to 1440, 0 to end)
        } else {
            emptyList()
        }
    }
}
