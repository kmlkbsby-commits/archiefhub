package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@Composable
fun ArchiefToastBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier.zIndex(9999f)
    ) {
        if (!message.isNullOrBlank()) {
            val lower = message.lowercase()
            val isBookmarkRemoved = listOf(
                "verwijderd", "removed", "entfernt", "supprimé", "retiré", "eliminado"
            ).any { lower.contains(it) }
            val isRemovedOrError = isBookmarkRemoved || listOf(
                "mislukt", "failed", "fehlgeschlagen", "échec", "error", "geannuleerd",
                "cancelled", "abgebrochen", "annulé", "cancelado",
                "verstoord", "interrupted", "unterbrochen", "interrompue", "interrumpida",
                "geen browser", "no browser", "kein browser", "aucun navigateur", "ningún navegador",
                "niet beschikbaar", "unavailable", "nicht verfügbar", "pas disponible", "no está disponible"
            ).any { lower.contains(it) }

            val isBookmark = listOf(
                "leeslijst", "opgeslagen", "bewaard", "favoriet",
                "reading list", "saved", "merkliste", "gespeichert",
                "liste de lecture", "enregistré", "lista de lectura", "guardado"
            ).any { lower.contains(it) }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 10.dp,
                border = BorderStroke(
                    1.dp,
                    if (isRemovedOrError) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    else Color(0xFF10B981).copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("archief_toast_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = when {
                        isBookmarkRemoved -> Icons.Default.BookmarkRemove
                        isRemovedOrError -> Icons.Default.ErrorOutline
                        isBookmark -> Icons.Default.BookmarkAdded
                        else -> Icons.Default.CheckCircle
                    }
                    val iconTint = when {
                        isRemovedOrError -> MaterialTheme.colorScheme.error
                        else -> Color(0xFF10B981)
                    }

                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }
    }
}
