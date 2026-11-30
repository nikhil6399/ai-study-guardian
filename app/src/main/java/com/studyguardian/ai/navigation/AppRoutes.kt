package com.studyguardian.ai.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable data object Home : AppRoute
    @Serializable data object Focus : AppRoute
    @Serializable data object Music : AppRoute
    @Serializable data object AiTeacher : AppRoute
    @Serializable data object Analytics : AppRoute
    @Serializable data object Profile : AppRoute

    // Secondary feature screens
    @Serializable data object SmartProtection : AppRoute
    @Serializable data object ScheduleManager : AppRoute
    @Serializable data object AiScheduleGenerator : AppRoute
    @Serializable data object SubjectManager : AppRoute
    @Serializable data object StudyPlanner : AppRoute
    @Serializable data object ExamCountdown : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data object AiSettings : AppRoute
    @Serializable data object FirebaseAccount : AppRoute
    @Serializable data object AdminDashboard : AppRoute
    @Serializable data object Privacy : AppRoute
    @Serializable data object PermissionsGuide : AppRoute
    @Serializable data object StudyAlarms : AppRoute
    @Serializable data object StudyTube : AppRoute
    @Serializable data object AiMockTest : AppRoute
}
