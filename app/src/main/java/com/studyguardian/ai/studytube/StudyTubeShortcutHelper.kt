package com.studyguardian.ai.studytube

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R

object StudyTubeShortcutHelper {
    const val SHORTCUT_ID = "study_tube_launcher"
    const val EXTRA_OPEN_DEST = "open_destination"
    const val DEST_STUDY_TUBE = "study_tube"
    const val DEST_MOCK_TEST = "mock_test"

    fun isPinSupported(context: Context): Boolean =
        ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    fun requestPinStudyTubeShortcut(context: Context): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_OPEN_DEST, DEST_STUDY_TUBE)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val shortcut = ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
            .setShortLabel("StudyTube")
            .setLongLabel("StudyTube • Study & Coding YouTube")
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_studytube_shortcut))
            .setIntent(launchIntent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }
}
