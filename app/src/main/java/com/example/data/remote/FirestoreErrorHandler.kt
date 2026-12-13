package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?
) {
    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val payload = try {
        JSONObject().apply {
            put("error", error.localizedMessage ?: error.message ?: "Unknown Firestore error")
            put("operationType", operationType.name)
            put("path", path ?: "")
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid ?: "")
                    put("email", currentUser?.email ?: "")
                    put("emailVerified", currentUser?.isEmailVerified ?: false)
                    put("isAnonymous", currentUser?.isAnonymous ?: false)
                }
            )
        }.toString()
    } catch (_: Exception) {
        "operation=${operationType.name} path=$path error=${error.message}"
    }

    try {
        Log.e("FirestoreError", payload, error)
    } catch (_: Throwable) {
        // Android Log unavailable in plain JVM tests
    }
}
