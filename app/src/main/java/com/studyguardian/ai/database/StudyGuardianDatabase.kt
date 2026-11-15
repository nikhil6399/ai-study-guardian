package com.studyguardian.ai.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
        MissedSessionEntity::class,
        StudyAlarmEntity::class
    ],
    version = 2,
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
    abstract fun alarmDao(): AlarmDao

    companion object {
        @Volatile
        private var INSTANCE: StudyGuardianDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_alarms` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subjectName` TEXT NOT NULL,
                        `hour` INTEGER NOT NULL,
                        `minute` INTEGER NOT NULL,
                        `repeatDaysMask` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `vibrate` INTEGER NOT NULL,
                        `soundEnabled` INTEGER NOT NULL,
                        `snoozeMinutes` INTEGER NOT NULL,
                        `autoStartFocusTimer` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): StudyGuardianDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudyGuardianDatabase::class.java,
                    "ai_study_guardian.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
