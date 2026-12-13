package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object ShareUtil {
    fun shareExportFile(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String,
        subject: String,
        languageCode: String = "nl"
    ): Boolean {
        val title = when (languageCode.lowercase()) {
            "en" -> "Export / Share via"
            "de" -> "Exportieren / Teilen über"
            "fr" -> "Exporter / Partager via"
            "es" -> "Exportar / Compartir vía"
            else -> "Exporteren / Delen via"
        }
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val file = File(exportDir, safeName)
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareText(
        context: Context,
        subject: String,
        body: String,
        chooserTitle: String = "Share",
        languageCode: String? = null
    ): Boolean {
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
        return try {
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareArchiveItem(
        context: Context,
        title: String,
        sourceName: String,
        summary: String,
        url: String? = null,
        languageCode: String = "nl"
    ): Boolean {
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
        return shareText(context = context, subject = title, body = body, languageCode = languageCode)
    }
}
