package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Country
import com.example.ui.theme.HeritageGoldDark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceRightsBadge(
    sourceName: String,
    dateDisplay: String,
    category: String? = null,
    rights: String? = null,
    verificationDate: String? = null,
    isNew: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isNew) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.tertiary
                ) {
                    Text(
                        text = "NIEUW",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (category != null) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Gecontroleerde bron",
                        tint = HeritageGoldDark,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = sourceName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = dateDisplay,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        if (rights != null) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Rechten: $rights",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
fun OfflineNoticeBanner(
    isOffline: Boolean = false,
    lastUpdatedText: String = "Vandaag 09:00"
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isOffline) Icons.Default.CloudOff else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (isOffline) MaterialTheme.colorScheme.error else HeritageGoldDark,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isOffline) {
                    "Offline stand — bewaarde artikelen en bronnen blijven beschikbaar"
                } else {
                    "Bijgewerkt: $lastUpdatedText • Gecontroleerde vakbronnen"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun CountryPickerDialog(
    currentCountryCode: String,
    onSelectCountry: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kies land van voorkeur", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "De nieuwsselectie en forumkanalen passen zich aan uw gekozen regio aan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Country.ALL.forEach { country ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCountry(country.code) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = country.code == currentCountryCode,
                            onClick = { onSelectCountry(country.code) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${country.flag}  ${country.name}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (country.code == currentCountryCode) FontWeight.Bold else FontWeight.Normal
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Klaar")
            }
        }
    )
}

/**
 * Universal modifier enabling mouse click-and-drag scrolling for both mouse and touch pointers.
 * Intercepts drag gestures in PointerEventPass.Initial without preventing clicks on child items.
 */
fun Modifier.mouseDragScroll(
    scrollableState: ScrollableState,
    coroutineScope: CoroutineScope
): Modifier = this.pointerInput(scrollableState) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var totalDrag = 0f
        var isDragging = false
        val touchSlop = viewConfiguration.touchSlop

        do {
            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            val dragDelta = change.position.y - change.previousPosition.y
            totalDrag += dragDelta

            if (!isDragging && abs(totalDrag) > touchSlop) {
                isDragging = true
            }

            if (isDragging && dragDelta != 0f) {
                change.consume()
                coroutineScope.launch {
                    scrollableState.scrollBy(-dragDelta)
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

/**
 * Enables smooth keyboard arrow-key navigation out of search fields.
 * Prevents the cursor from getting stuck in single-line search fields when pressing down or up arrows.
 */
fun Modifier.searchKeyboardNavigation(
    focusManager: FocusManager,
    onDown: () -> Unit,
    onUp: (() -> Unit)? = null
): Modifier = this.onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown) {
        when (event.key) {
            Key.DirectionDown -> {
                focusManager.clearFocus()
                onDown()
                true
            }
            Key.DirectionUp -> {
                if (onUp != null) {
                    focusManager.clearFocus()
                    onUp()
                    true
                } else false
            }
            Key.Enter -> {
                focusManager.clearFocus()
                true
            }
            else -> false
        }
    } else false
}

/**
 * Universal modifier enabling keyboard Up/Down/PageUp/PageDown scrolling.
 */
fun Modifier.keyboardScrollable(
    scrollableState: ScrollableState,
    coroutineScope: CoroutineScope
): Modifier = this
    .focusable()
    .onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown) {
            when (event.key) {
                Key.DirectionDown -> {
                    coroutineScope.launch {
                        scrollableState.scrollBy(220f)
                    }
                    true
                }
                Key.DirectionUp -> {
                    coroutineScope.launch {
                        scrollableState.scrollBy(-220f)
                    }
                    true
                }
                Key.PageDown -> {
                    coroutineScope.launch {
                        scrollableState.scrollBy(600f)
                    }
                    true
                }
                Key.PageUp -> {
                    coroutineScope.launch {
                        scrollableState.scrollBy(-600f)
                    }
                    true
                }
                else -> false
            }
        } else false
    }

/**
 * Combined modifier for mouse dragging and keyboard arrow navigation.
 */
fun Modifier.adaptiveScroll(
    scrollableState: ScrollableState,
    coroutineScope: CoroutineScope
): Modifier = this
    .mouseDragScroll(scrollableState, coroutineScope)
    .keyboardScrollable(scrollableState, coroutineScope)


