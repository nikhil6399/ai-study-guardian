package com.studyguardian.ai.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.studyguardian.ai.data.AiChatMessageEntity
import com.studyguardian.ai.data.AppRuleEntity
import com.studyguardian.ai.data.BlockedEventEntity
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.MissedSessionEntity
import com.studyguardian.ai.data.ScheduleSessionEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.StudyAlarmEntity
import com.studyguardian.ai.data.StudyLogEntity
import com.studyguardian.ai.data.StudyPlanEntity
import com.studyguardian.ai.data.SubjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM student_profile WHERE id = 1")
    fun observeProfile(): Flow<StudentProfileEntity?>

    @Query("SELECT * FROM student_profile WHERE id = 1")
    suspend fun getProfileOnce(): StudentProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: StudentProfileEntity)

    @Query("DELETE FROM student_profile")
    suspend fun clearAll()
}

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY isSelected DESC, id ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY isSelected DESC, id ASC")
    suspend fun getSubjectsOnce(): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(subjects: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubject(subject: SubjectEntity): Long

    @Delete
    suspend fun deleteSubject(subject: SubjectEntity)

    @Query("DELETE FROM subjects")
    suspend fun clearAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_sessions ORDER BY dayOfWeek ASC, startMinuteOfDay ASC")
    fun observeAllSessions(): Flow<List<ScheduleSessionEntity>>

    @Query("SELECT * FROM schedule_sessions ORDER BY dayOfWeek ASC, startMinuteOfDay ASC")
    suspend fun getAllSessionsOnce(): List<ScheduleSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ScheduleSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<ScheduleSessionEntity>)

    @Update
    suspend fun updateSession(session: ScheduleSessionEntity)

    @Query("DELETE FROM schedule_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("DELETE FROM schedule_sessions WHERE dayOfWeek = :dayOfWeek AND scheduleType = :scheduleType")
    suspend fun deleteDaySchedule(dayOfWeek: Int, scheduleType: String)

    @Query("DELETE FROM schedule_sessions WHERE scheduleType = :scheduleType")
    suspend fun deleteByScheduleType(scheduleType: String)

    @Query("UPDATE schedule_sessions SET isEnabled = :enabled WHERE dayOfWeek = :dayOfWeek")
    suspend fun setDayEnabled(dayOfWeek: Int, enabled: Boolean)

    @Query("DELETE FROM schedule_sessions")
    suspend fun clearAll()
}

@Dao
interface StudyLogDao {
    @Query("SELECT * FROM study_logs ORDER BY timestampMillis DESC")
    fun observeAllLogs(): Flow<List<StudyLogEntity>>

    @Query("SELECT * FROM study_logs WHERE dateEpochDay >= :fromEpochDay ORDER BY timestampMillis DESC")
    fun observeLogsSince(fromEpochDay: Long): Flow<List<StudyLogEntity>>

    @Query("SELECT * FROM study_logs ORDER BY timestampMillis DESC")
    suspend fun getAllLogsOnce(): List<StudyLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: StudyLogEntity): Long

    @Query("DELETE FROM study_logs")
    suspend fun clearAll()
}

@Dao
interface BlockerDao {
    @Query("SELECT * FROM blocked_events ORDER BY timestampMillis DESC LIMIT 200")
    fun observeBlockedEvents(): Flow<List<BlockedEventEntity>>

    @Query("SELECT * FROM blocked_events ORDER BY timestampMillis DESC")
    suspend fun getBlockedEventsOnce(): List<BlockedEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedEvent(event: BlockedEventEntity): Long

    @Query("UPDATE blocked_events SET isFalsePositive = 1 WHERE id = :eventId")
    suspend fun markFalsePositive(eventId: Long)

    @Query("SELECT * FROM app_rules ORDER BY appLabel ASC")
    fun observeAppRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAppRulesOnce(): List<AppRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRule(rule: AppRuleEntity)

    @Query("DELETE FROM app_rules WHERE packageName = :packageName")
    suspend fun deleteAppRule(packageName: String)

    @Query("DELETE FROM blocked_events")
    suspend fun clearEvents()

    @Query("DELETE FROM app_rules")
    suspend fun clearRules()
}

@Dao
interface ExamCountdownDao {
    @Query("SELECT * FROM exam_countdowns ORDER BY examDateEpochDay ASC")
    fun observeExams(): Flow<List<ExamCountdownEntity>>

    @Query("SELECT * FROM exam_countdowns ORDER BY examDateEpochDay ASC")
    suspend fun getExamsOnce(): List<ExamCountdownEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExam(exam: ExamCountdownEntity): Long

    @Query("DELETE FROM exam_countdowns WHERE id = :id")
    suspend fun deleteExamById(id: Long)

    @Query("DELETE FROM exam_countdowns")
    suspend fun clearAll()
}

@Dao
interface StudyPlanDao {
    @Query("SELECT * FROM study_plans ORDER BY generatedAtMillis DESC")
    fun observePlans(): Flow<List<StudyPlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: StudyPlanEntity): Long

    @Query("DELETE FROM study_plans WHERE id = :id")
    suspend fun deletePlanById(id: Long)

    @Query("DELETE FROM study_plans")
    suspend fun clearAll()
}

@Dao
interface AiChatDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY timestampMillis ASC")
    fun observeMessages(): Flow<List<AiChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AiChatMessageEntity): Long

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAll()
}

@Dao
interface MissedSessionDao {
    @Query("SELECT * FROM missed_sessions ORDER BY dateEpochDay DESC, scheduledStartMinute DESC LIMIT 50")
    fun observeMissedSessions(): Flow<List<MissedSessionEntity>>

    @Query("SELECT * FROM missed_sessions WHERE dateEpochDay = :epochDay AND scheduleSessionId = :sessionId LIMIT 1")
    suspend fun findByDateAndSession(epochDay: Long, sessionId: Long): MissedSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMissedSession(missed: MissedSessionEntity)

    @Query("UPDATE missed_sessions SET acknowledged = 1 WHERE id = :id")
    suspend fun acknowledge(id: Long)

    @Query("DELETE FROM missed_sessions")
    suspend fun clearAll()
}

@Dao
interface AlarmDao {
    @Query("SELECT * FROM study_alarms ORDER BY hour ASC, minute ASC, id ASC")
    fun observeAlarms(): Flow<List<StudyAlarmEntity>>

    @Query("SELECT * FROM study_alarms ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getAlarmsOnce(): List<StudyAlarmEntity>

    @Query("SELECT * FROM study_alarms WHERE id = :id LIMIT 1")
    suspend fun getAlarmById(id: Long): StudyAlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarm(alarm: StudyAlarmEntity): Long

    @Query("UPDATE study_alarms SET isEnabled = :enabled WHERE id = :id")
    suspend fun setAlarmEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM study_alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: Long)

    @Query("DELETE FROM study_alarms")
    suspend fun clearAll()
}
