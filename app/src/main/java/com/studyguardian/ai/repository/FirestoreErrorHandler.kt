package com.studyguardian.ai.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val rootError = generateSequence(exception) { it.cause }
        .firstOrNull { it is FirebaseFirestoreException }
        ?: generateSequence(exception) { it.cause }
            .firstOrNull { it !is CancellationException }
        ?: exception

    // Never put account identifiers, email, document paths, or raw server
    // messages into device logs. Return a sanitized diagnostic to callers too.
    val safeType = if (rootError is FirebaseFirestoreException) {
        "Firestore_" + rootError.code.name
    } else {
        rootError.javaClass.simpleName.ifBlank { "UnknownError" }
    }
    val diagnostic = JSONObject().apply {
        put("errorType", safeType)
        put("operation", operationType.value)
    }.toString()
    Log.e("FirestoreError", diagnostic)
    return diagnostic
}

fun friendlyFirestoreMessage(exception: Throwable): String {
    val root = generateSequence(exception) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    val msg = root?.message ?: exception.localizedMessage.orEmpty()
    return when {
        root?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Please verify your signed-in account or admin access."
        msg.contains("Quota exceeded", ignoreCase = true) ->
            "Daily free-tier Firestore quota reached. It resets tomorrow; local study tools continue working."
        root?.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Cloud Firestore temporarily unavailable. Changes are saved locally."
        else -> msg.ifBlank { "Unable to sync with Cloud Firestore right now." }
    }
}
