package com.studyguardian.ai.analytics

import com.studyguardian.ai.data.BlockedEventEntity
import com.studyguardian.ai.data.ScheduleSessionEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.StudyLogEntity
import com.studyguardian.ai.data.SubjectEntity
import com.studyguardian.ai.utils.TimeUtils
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class DailyMinutesPoint(
    val epochDay: Long,
    val label: String,
    val minutes: Int
)

data class SubjectProgressStat(
    val subjectName: String,
    val studiedMinutesWeek: Int,
    val targetMinutesWeek: Int,
    val completionRatio: Float,
    val chaptersCompleted: Int,
    val chaptersTotal: Int,
    val questionsSolved: Int,
    val isWeak: Boolean,
    val colorHex: Long
)

data class CategoryCountStat(
    val categoryName: String,
    val count: Int
)

data class StudyAnalyticsSnapshot(
    val todayMinutes: Int,
    val dailyTargetMinutes: Int,
    val remainingTargetMinutes: Int,
    val focusScore: Int,
    val completedSessionsToday: Int,
    val currentStreakDays: Int,
    val weeklyTotalMinutes: Int,
    val monthlyTotalMinutes: Int,
    val weeklySeries: List<DailyMinutesPoint>,
    val monthlySeries: List<DailyMinutesPoint>,
    val subjectStats: List<SubjectProgressStat>,
    val blockedTodayCount: Int,
    val blockedWeekCount: Int,
    val blockedByCategory: List<CategoryCountStat>,
    val distractionTrendSeries: List<DailyMinutesPoint>,
    val revisionProgressPercent: Int,
    val dailyReportSummary: String
)

object StudyAnalyticsCalculator {

    fun compute(
        profile: StudentProfileEntity?,
        subjects: List<SubjectEntity>,
        logs: List<StudyLogEntity>,
        blockedEvents: List<BlockedEventEntity>,
        sessions: List<ScheduleSessionEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StudyAnalyticsSnapshot {
        val today = LocalDate.now(zoneId)
        val todayEpoch = today.toEpochDay()
        val dailyTargetMinutes = ((profile?.dailyAvailableHours ?: 6f) * 60f).roundToInt().coerceAtLeast(30)

        val todayLogs = logs.filter { it.dateEpochDay == todayEpoch }
        val todayMinutes = todayLogs.sumOf { it.durationMinutes }
        val remainingMinutes = (dailyTargetMinutes - todayMinutes).coerceAtLeast(0)
        val completedSessionsToday = todayLogs.count { it.durationMinutes >= 10 }

        val validBlocked = blockedEvents.filter { !it.isFalsePositive }
        val blockedToday = validBlocked.count { it.dateEpochDay == todayEpoch }
        val weekStartEpoch = today.minusDays(6).toEpochDay()
        val blockedWeek = validBlocked.count { it.dateEpochDay >= weekStartEpoch }

        // Focus Score based on actual recorded logs & distraction ratio
        val focusScore = if (todayLogs.isEmpty() && blockedToday == 0) {
            0
        } else {
            val avgLogScore = if (todayLogs.isNotEmpty()) {
                todayLogs.map { it.focusScore }.average()
            } else {
                50.0
            }
            val targetProgress = (todayMinutes.toDouble() / dailyTargetMinutes.toDouble()).coerceIn(0.0, 1.0) * 100.0
            val penalty = (blockedToday * 4).coerceAtMost(30)
            (((avgLogScore * 0.6) + (targetProgress * 0.4)) - penalty).roundToInt().coerceIn(0, 100)
        }

        // Streak calculation from consecutive days with at least 15 mins logged
        val activeDays = logs.groupBy { it.dateEpochDay }
            .filterValues { dayLogs -> dayLogs.sumOf { it.durationMinutes } >= 15 }
            .keys
        var streak = 0
        var checkDay = if (activeDays.contains(todayEpoch)) todayEpoch else todayEpoch - 1
        while (activeDays.contains(checkDay)) {
            streak++
            checkDay--
        }

        // Weekly 7-day series
        val weeklySeries = (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val epoch = day.toEpochDay()
            DailyMinutesPoint(
                epochDay = epoch,
                label = TimeUtils.dayNameShort(day.dayOfWeek.value),
                minutes = logs.filter { it.dateEpochDay == epoch }.sumOf { it.durationMinutes }
            )
        }
        val weeklyTotalMinutes = weeklySeries.sumOf { it.minutes }

        // Monthly 4-week / 30-day buckets (last 14 days granular or 30-day total + 5-day buckets)
        val monthStartEpoch = today.minusDays(29).toEpochDay()
        val monthlyTotalMinutes = logs.filter { it.dateEpochDay >= monthStartEpoch }.sumOf { it.durationMinutes }
        val monthlySeries = (5 downTo 0).map { bucket ->
            val endDay = today.minusDays((bucket * 5).toLong())
            val startDay = endDay.minusDays(4)
            val mins = logs.filter { it.dateEpochDay in startDay.toEpochDay()..endDay.toEpochDay() }
                .sumOf { it.durationMinutes }
            DailyMinutesPoint(
                epochDay = endDay.toEpochDay(),
                label = TimeUtils.formatEpochDayShort(endDay.toEpochDay()),
                minutes = mins
            )
        }

        // Subject-wise stats
        val selectedSubjects = subjects.filter { it.isSelected }
        val subjectStats = selectedSubjects.map { sub ->
            val studiedWeek = logs
                .filter { it.dateEpochDay >= weekStartEpoch && it.subjectName.equals(sub.name, ignoreCase = true) }
                .sumOf { it.durationMinutes }
            val targetWeekMins = (sub.targetHoursPerWeek * 60f).roundToInt().coerceAtLeast(60)
            SubjectProgressStat(
                subjectName = sub.name,
                studiedMinutesWeek = studiedWeek,
                targetMinutesWeek = targetWeekMins,
                completionRatio = (studiedWeek.toFloat() / targetWeekMins.toFloat()).coerceIn(0f, 1f),
                chaptersCompleted = sub.chaptersCompleted,
                chaptersTotal = sub.chaptersTotal.coerceAtLeast(1),
                questionsSolved = sub.questionsSolved,
                isWeak = sub.isWeak,
                colorHex = sub.colorHex
            )
        }

        // Distraction trends & categories
        val blockedByCategory = validBlocked
            .filter { it.dateEpochDay >= weekStartEpoch }
            .groupBy { it.categoryName }
            .map { (cat, list) -> CategoryCountStat(cat, list.size) }
            .sortedByDescending { it.count }

        val distractionTrendSeries = (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val epoch = day.toEpochDay()
            DailyMinutesPoint(
                epochDay = epoch,
                label = TimeUtils.dayNameShort(day.dayOfWeek.value),
                minutes = validBlocked.count { it.dateEpochDay == epoch }
            )
        }

        val totalChapters = selectedSubjects.sumOf { it.chaptersTotal.coerceAtLeast(1) }
        val doneChapters = selectedSubjects.sumOf { it.chaptersCompleted.coerceAtMost(it.chaptersTotal) }
        val revisionProgress = if (totalChapters > 0) {
            ((doneChapters.toFloat() / totalChapters.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else 0

        val scheduledStudyToday = sessions.count {
            it.dayOfWeek == today.dayOfWeek.value && it.isEnabled && !it.isBreak
        }
        val dailyReport = buildString {
            append("Recorded ${TimeUtils.formatDurationMinutes(todayMinutes)} of study across $completedSessionsToday session(s) today ")
            append("(target: ${TimeUtils.formatDurationMinutes(dailyTargetMinutes)}). ")
            if (scheduledStudyToday > 0) {
                append("$scheduledStudyToday study slot(s) scheduled today. ")
            }
            if (blockedToday > 0) {
                append("Smart Shield intercepted $blockedToday distraction attempt(s) today.")
            } else {
                append("Zero distraction blocks triggered today.")
            }
        }

        return StudyAnalyticsSnapshot(
            todayMinutes = todayMinutes,
            dailyTargetMinutes = dailyTargetMinutes,
            remainingTargetMinutes = remainingMinutes,
            focusScore = focusScore,
            completedSessionsToday = completedSessionsToday,
            currentStreakDays = streak,
            weeklyTotalMinutes = weeklyTotalMinutes,
            monthlyTotalMinutes = monthlyTotalMinutes,
            weeklySeries = weeklySeries,
            monthlySeries = monthlySeries,
            subjectStats = subjectStats,
            blockedTodayCount = blockedToday,
            blockedWeekCount = blockedWeek,
            blockedByCategory = blockedByCategory,
            distractionTrendSeries = distractionTrendSeries,
            revisionProgressPercent = revisionProgress,
            dailyReportSummary = dailyReport
        )
    }
}
