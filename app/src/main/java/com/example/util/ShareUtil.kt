package com.example.util

import android.content.Context
import android.content.Intent

/**
 * Native Android ShareSheet helper (Intent.ACTION_SEND) for archival news, dossiers,
 * records, events, vacancies, and AVG/GDPR data exports.
 */
object ShareUtil {
    fun shareText(
        context: Context,
        subject: String,
        body: String,
        chooserTitle: String = "Delen via"
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            // Gracefully ignore when no share target is available (e.g., headless test env)
        }
    }

    fun shareArchiveItem(
        context: Context,
        title: String,
        sourceName: String,
        summary: String,
        url: String? = null
    ) {
        val body = buildString {
            appendLine(title)
            appendLine()
            appendLine("Bron: $sourceName")
            if (summary.isNotBlank()) {
                appendLine()
                appendLine(summary)
            }
            if (!url.isNullOrBlank()) {
                appendLine()
                appendLine("Officiële link: $url")
            }
            appendLine()
            append("Gedeeld via ArchiefHub")
        }
        shareText(context = context, subject = title, body = body)
    }
}
