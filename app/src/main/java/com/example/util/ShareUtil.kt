package com.example.util

import android.content.Context
import android.content.Intent

object ShareUtil {
    fun shareText(
        context: Context,
        subject: String,
        body: String,
        chooserTitle: String = "Share",
        languageCode: String? = null
    ) {
        val title = if (languageCode != null) {
            when (languageCode.lowercase()) {
                "en" -> "Share via"
                "de" -> "Teilen über"
                "fr" -> "Partager via"
                "es" -> "Compartir vía"
                else -> "Delen via"
            }
        } else {
            chooserTitle
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            // Gracefully ignore when no share target is available
        }
    }

    fun shareArchiveItem(
        context: Context,
        title: String,
        sourceName: String,
        summary: String,
        url: String? = null,
        languageCode: String = "nl"
    ) {
        val (sourcePrefix, linkPrefix, footer) = when (languageCode.lowercase()) {
            "en" -> Triple("Source:", "Official link:", "Shared via ArchiefHub")
            "de" -> Triple("Quelle:", "Offizieller Link:", "Geteilt über ArchiefHub")
            "fr" -> Triple("Source :", "Lien officiel :", "Partagé via ArchiefHub")
            "es" -> Triple("Fuente:", "Enlace oficial:", "Compartido vía ArchiefHub")
            else -> Triple("Bron:", "Officiële link:", "Gedeeld via ArchiefHub")
        }
        val body = buildString {
            appendLine(title)
            appendLine()
            appendLine("$sourcePrefix $sourceName")
            if (summary.isNotBlank()) {
                appendLine()
                appendLine(summary)
            }
            if (!url.isNullOrBlank()) {
                appendLine()
                appendLine("$linkPrefix $url")
            }
            appendLine()
            append(footer)
        }
        shareText(context = context, subject = title, body = body, languageCode = languageCode)
    }
}
