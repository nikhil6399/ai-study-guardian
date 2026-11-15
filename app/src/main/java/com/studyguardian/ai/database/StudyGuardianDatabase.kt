package com.studyguardian.ai.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.studyguardian.ai.data.AiChatMessageEntity
import com.studyguardian.ai.data.AppRuleEntity
import com.studyguardian.ai.data.BlockedEventEntity
import com.studyguardian.ai.data.ExamCountdownEntity
import com.studyguardian.ai.data.MissedSessionEntity
import com.studyguardian.ai.data.ScheduleSessionEntity
import com.studyguardian.ai.data.StudentProfileEntity
import com.studyguardian.ai.data.StudyLogEntity
import com.studyguardian.ai.data.StudyPlanEntity
import com.studyguardian.ai.data.SubjectEntity

@Database(
    entities = [
        StudentProfileEntity::class,
        SubjectEntity::class,
        ScheduleSessionEntity::class,
        StudyLogEntity::class,
        BlockedEventEntity::class,
        AppRuleEntity::class,
        ExamCountdownEntity::class,
        StudyPlanEntity::class,
        AiChatMessageEntity::class,
        MissedSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StudyGuardianDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun subjectDao(): SubjectDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun studyLogDao(): StudyLogDao
    abstract fun blockerDao(): BlockerDao
    abstract fun examCountdownDao(): ExamCountdownDao
    abstract fun studyPlanDao(): StudyPlanDao
    abstract fun aiChatDao(): AiChatDao
    abstract fun missedSessionDao(): MissedSessionDao

    companion object {
        @Volatile
        private var INSTANCE: StudyGuardianDatabase? = null

        fun getInstance(context: Context): StudyGuardianDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudyGuardianDatabase::class.java,
                    "ai_study_guardian.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
