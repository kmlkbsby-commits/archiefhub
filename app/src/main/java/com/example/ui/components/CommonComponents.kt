package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Country
import com.example.ui.theme.HeritageGoldDark
import com.example.util.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun AdaptiveText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = 2,
    minFontSize: TextUnit = 9.5.sp,
    textAlign: TextAlign? = null,
    softWrap: Boolean = true
) {
    val baseFontSize = if (style.fontSize.isSpecified) style.fontSize else 14.sp
    var currentFontSize by remember(text, baseFontSize) { mutableStateOf(baseFontSize) }

    val scaledLineHeight = remember(style.lineHeight, baseFontSize, currentFontSize) {
        if (style.lineHeight.isSpecified && baseFontSize.value > 0f) {
            val ratio = currentFontSize.value / baseFontSize.value
            (style.lineHeight.value * ratio).sp
        } else {
            TextUnit.Unspecified
        }
    }

    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = style.copy(
            fontSize = currentFontSize,
            lineHeight = scaledLineHeight
        ),
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && currentFontSize.value > minFontSize.value) {
                val steppedDown = (currentFontSize.value * 0.9f).coerceAtLeast(minFontSize.value)
                if (steppedDown < currentFontSize.value) {
                    currentFontSize = steppedDown.sp
                }
            }
        }
    )
}

@Composable
fun <T> ArchiefPillTabRow(
    items: List<T>,
    selectedIndex: Int,
    labelFor: (T) -> String,
    tagFor: (Int, T) -> String,
    onSelect: (Int, T) -> Unit,
    modifier: Modifier = Modifier,
    rowTag: String? = null,
    compactFit: Boolean = false
) {
    val listState = rememberLazyListState()
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val useTightPills = compactFit && fontScale <= 1.15f

    LaunchedEffect(selectedIndex, items.size) {
        if (selectedIndex in items.indices) {
            listState.animateScrollToItem(selectedIndex)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(
                    horizontal = if (compactFit) 20.dp else 16.dp,
                    vertical = if (compactFit) 4.dp else 8.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(if (useTightPills) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (rowTag != null) it.testTag(rowTag) else it }
            ) {
                itemsIndexed(items) { index, item ->
                    val isSelected = index == selectedIndex
                    val label = labelFor(item)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onSelect(index, item) }
                            .testTag(tagFor(index, item))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                }
                            )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(
                                    horizontal = if (useTightPills) 8.dp else 14.dp,
                                    vertical = 7.dp
                                )
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = if (useTightPills) 11.5.sp else 13.sp,
                                        letterSpacing = if (useTightPills) (-0.2).sp else 0.sp
                                    ),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                thickness = 1.dp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiefWideDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 620.dp,
    topBanner: (@Composable () -> Unit)? = null,
    header: @Composable () -> Unit,
    actions: (@Composable FlowRowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = (maxHeight * 0.9f).coerceAtMost(740.dp)

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = modifier
                    .fillMaxWidth(0.96f)
                    .widthIn(max = maxWidth)
                    .heightIn(max = maxDialogHeight)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    if (topBanner != null) {
                        topBanner()
                    }

                    header()

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        content = content
                    )

                    if (actions != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            content = actions
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceRightsBadge(
    sourceName: String,
    dateDisplay: String,
    category: String? = null,
    rights: String? = null,
    verificationDate: String? = null,
    isNew: Boolean = false,
    languageCode: String = "nl"
) {
    val strings = AppStrings.get(languageCode)
    val localizedCategory = category?.let { strings.localizeCategory(it) }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (isNew || localizedCategory != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isNew) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiary
                    ) {
                        Text(
                            text = strings.newBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                if (localizedCategory != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = localizedCategory,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = strings.verifiedSourceBadge,
                tint = HeritageGoldDark,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "$sourceName  •  $dateDisplay",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (rights != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${strings.rightsLabel} $rights",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
fun OfflineNoticeBanner(
    isOffline: Boolean = false,
    lastUpdatedText: String = "09:00",
    languageCode: String = "nl"
) {
    val strings = AppStrings.get(languageCode)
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
                    strings.offlineNotice
                } else {
                    "${strings.onlineNoticePrefix} ${strings.todayLabel} $lastUpdatedText • ${strings.verifiedSourceBadge}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CountryPickerDialog(
    currentCountryCode: String,
    languageCode: String = "nl",
    onSelectCountry: (String) -> Unit,
    onDismiss: () -> Unit,
    hasPreviouslyRequestedLocation: Boolean = false,
    isDetectingLocation: Boolean = false,
    statusNotice: String? = null,
    onMarkLocationPermissionRequested: () -> Unit = {},
    onDetectRegion: () -> Unit = {},
    onSettingsLaunchFailed: () -> Unit = {}
) {
    val strings = AppStrings.get(languageCode)
    val scrollState = rememberScrollState()
    ArchiefWideDialog(
        onDismissRequest = onDismiss,
        maxWidth = 480.dp,
        topBanner = {
            ArchiefToastBanner(
                message = statusNotice,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        },
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.settingCountry,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                }
            }
        },
        actions = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(strings.close)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
        ) {
            LocationPermissionActionCard(
                languageCode = languageCode,
                hasPreviouslyRequested = hasPreviouslyRequestedLocation,
                isDetecting = isDetectingLocation,
                onMarkPermissionRequested = onMarkLocationPermissionRequested,
                onDetectRegion = onDetectRegion,
                onSettingsLaunchFailed = onSettingsLaunchFailed
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(8.dp))

            Country.ALL.forEach { country ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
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
                        text = "${country.flag}  ${country.displayName(languageCode)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (country.code == currentCountryCode) FontWeight.Bold else FontWeight.Normal
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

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

fun Modifier.keyboardScrollable(
    scrollableState: ScrollableState,
    coroutineScope: CoroutineScope
): Modifier = this
    .focusable()
    .onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown) {
            when (event.key) {
                Key.DirectionDown -> {
                    coroutineScope.launch { scrollableState.scrollBy(220f) }
                    true
                }
                Key.DirectionUp -> {
                    coroutineScope.launch { scrollableState.scrollBy(-220f) }
                    true
                }
                Key.PageDown -> {
                    coroutineScope.launch { scrollableState.scrollBy(600f) }
                    true
                }
                Key.PageUp -> {
                    coroutineScope.launch { scrollableState.scrollBy(-600f) }
                    true
                }
                else -> false
            }
        } else false
    }

fun Modifier.adaptiveScroll(
    scrollableState: ScrollableState,
    coroutineScope: CoroutineScope
): Modifier = this
    .mouseDragScroll(scrollableState, coroutineScope)
    .keyboardScrollable(scrollableState, coroutineScope)
