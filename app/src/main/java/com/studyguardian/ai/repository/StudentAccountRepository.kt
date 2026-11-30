package com.studyguardian.ai.repository

import android.content.Context

/**
 * Retained as a constructor-compatible local stub for existing ViewModel wiring.
 * Student accounts, cloud synchronization and remote admin have been removed.
 */
data class StudentCloudAccount(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val accountStatus: String = "LOCAL",
    val isSuspended: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val examTarget: String = ""
)

class StudentAccountRepository(@Suppress("UNUSED_PARAMETER") context: Context)
