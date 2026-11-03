package com.example.ui.agenda

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.FilledTonalButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.example.data.model.SpecialCalendarDay
import com.example.data.model.SpecialDayCategory
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoCameraFront
import androidx.compose.material3.AlertDialog
import com.example.ui.components.ArchiefToastBanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.example.data.model.EventItem
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.keyboardScrollable
import com.example.ui.components.mouseDragScroll
import com.example.ui.components.searchKeyboardNavigation
import com.example.ui.theme.ArchiveNavy
import com.example.ui.theme.HeritageGold
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.viewmodel.ArchiefViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgendaScreen(
    viewModel: ArchiefViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val savedItems by viewModel.savedItems.collectAsState()
    val savedIds = savedItems.map { it.id }.toSet()
    val statusNotice by viewModel.statusNotice.collectAsState()

    // Dynamic Date Initialization - always starts strictly with device current date (LocalDate.now())
    var today by remember { mutableStateOf(LocalDate.now()) }
    var currentYearMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(today) }

    // Dynamic Time Flow - adapts automatically when app resumes or day changes
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val newToday = LocalDate.now()
        if (newToday != today) {
            val wasCurrentMonth = currentYearMonth == YearMonth.from(today)
            val wasTodaySelected = selectedDate == today
            today = newToday
            if (wasCurrentMonth) {
                currentYearMonth = YearMonth.from(newToday)
            }
            if (wasTodaySelected) {
                selectedDate = newToday
            }
        }
    }

    var selectedCategory by remember { mutableStateOf("Alle") }
    var timeFilter by remember { mutableStateOf("Alle") } // "Alle", "Aankomend", "Afgelopen"
    var isCalendarExpanded by remember { mutableStateOf(false) }
    var searchEventQuery by remember { mutableStateOf("") }
    var viewingEventDetails by remember { mutableStateOf<EventItem?>(null) }

    val filterOptions = listOf("Alle", "Bijeenkomst", "Congres", "Seminar", "Webinar", "Cursus")
    val timeOptions = listOf("Alle", "Aankomend", "Afgelopen")

    // Filter events
    val allEvents = viewModel.repository.events
    val now = System.currentTimeMillis()
    val filteredEvents = allEvents.filter { event ->
        val eventDate = event.toLocalDate()
        val matchesTime = when (timeFilter) {
            "Aankomend" -> event.endTimestamp >= now
            "Afgelopen" -> event.endTimestamp < now
            else -> true
        }
        val matchesCategory = selectedCategory == "Alle" || event.category.equals(selectedCategory, ignoreCase = true)
        val matchesDate = if (selectedDate != null) {
            eventDate == selectedDate
        } else {
            eventDate.year == currentYearMonth.year && eventDate.month == currentYearMonth.month
        }
        val matchesSearch = searchEventQuery.isBlank() ||
                event.title.contains(searchEventQuery, ignoreCase = true) ||
                event.organizer.contains(searchEventQuery, ignoreCase = true) ||
                event.speakers.contains(searchEventQuery, ignoreCase = true) ||
                event.locationOrOnline.contains(searchEventQuery, ignoreCase = true)

        matchesTime && matchesCategory && matchesDate && matchesSearch
    }

    // Days in current selected month with scheduled events
    val eventDaysInSelectedMonth = allEvents.mapNotNull { event ->
        val eventDate = event.toLocalDate()
        if (eventDate.year == currentYearMonth.year && eventDate.month == currentYearMonth.month) {
            eventDate.dayOfMonth
        } else null
    }.toSet()

    // Officiële Nederlandse feestdagen (Rijksoverheid)
    val allSpecialDays = viewModel.repository.specialCalendarDays
    val monthSpecialDays = allSpecialDays.filter { specialDay ->
        specialDay.yearMonth.year == currentYearMonth.year && specialDay.yearMonth.month == currentYearMonth.month
    }

    val publicHolidayDaysInMonth = monthSpecialDays
        .filter { it.category == SpecialDayCategory.PUBLIC_HOLIDAY }
        .map { it.dayNumber }
        .toSet()

    val heritageDaysInMonth = emptySet<Int>()

    val filteredSpecialDays = monthSpecialDays.filter { specialDay ->
        val matchesDay = if (selectedDate != null) {
            specialDay.yearMonth.year == selectedDate!!.year &&
            specialDay.yearMonth.month == selectedDate!!.month &&
            specialDay.dayNumber == selectedDate!!.dayOfMonth
        } else true
        val matchesSearch = searchEventQuery.isBlank() ||
                specialDay.title.contains(searchEventQuery, ignoreCase = true) ||
                specialDay.description.contains(searchEventQuery, ignoreCase = true) ||
                specialDay.officialAuthority.contains(searchEventQuery, ignoreCase = true)
        matchesDay && matchesSearch
    }

    val listState = rememberLazyListState()
    val weekRowState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val isCurrentMonth = currentYearMonth == YearMonth.from(today)
    LaunchedEffect(today, currentYearMonth) {
        if (isCurrentMonth) {
            val targetIndex = maxOf(0, today.dayOfMonth - 2)
            weekRowState.animateScrollToItem(targetIndex)
        } else {
            weekRowState.scrollToItem(0)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .adaptiveScroll(listState, coroutineScope)
            .testTag("agenda_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Top Calendar Header Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Month Selector Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = currentYearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("nl"))).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Quick "Vandaag" button if not currently viewing today
                        if (!isCurrentMonth || selectedDate != today) {
                            FilledTonalButton(
                                onClick = {
                                    currentYearMonth = YearMonth.from(today)
                                    selectedDate = today
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .height(30.dp)
                                    .testTag("btn_today_jump")
                            ) {
                                Text(
                                    text = "Vandaag",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        // Month switch buttons
                        IconButton(
                            onClick = {
                                currentYearMonth = currentYearMonth.minusMonths(1)
                                selectedDate = null
                            },
                            modifier = Modifier.size(32.dp).testTag("btn_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Vorige maand",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                currentYearMonth = currentYearMonth.plusMonths(1)
                                selectedDate = null
                            },
                            modifier = Modifier.size(32.dp).testTag("btn_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Volgende maand",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Toggle Expand/Collapse Calendar Grid
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isCalendarExpanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .clickable { isCalendarExpanded = !isCalendarExpanded }
                                .testTag("btn_toggle_calendar_expand")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isCalendarExpanded) "Weekoverzicht" else "Maandoverzicht",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = if (isCalendarExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isCalendarExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isCalendarExpanded) "Maandoverzicht inklappen" else "Maandoverzicht openen",
                                    tint = if (isCalendarExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Expandable Month Calendar Grid
                AnimatedVisibility(
                    visible = isCalendarExpanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        // Weekday labels
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            listOf("Ma", "Di", "Wo", "Do", "Vr", "Za", "Zo").forEach { dayLabel ->
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(36.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Month Grid Days - dynamically calculated for any month and year
                        val daysCount = currentYearMonth.lengthOfMonth()
                        val firstDayOfWeek = currentYearMonth.atDay(1).dayOfWeek.value // 1 (Mon) to 7 (Sun)
                        val startOffset = firstDayOfWeek - 1 // zero-indexed offset
                        val totalCells = ((daysCount + startOffset + 6) / 7) * 7

                        for (week in 0 until totalCells / 7) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                for (dayIndex in 0..6) {
                                    val cellNumber = week * 7 + dayIndex
                                    val dayNum = cellNumber - startOffset + 1
                                    if (dayNum in 1..daysCount) {
                                        val cellDate = currentYearMonth.atDay(dayNum)
                                        val hasEvent = eventDaysInSelectedMonth.contains(dayNum)
                                        val isSelected = selectedDate == cellDate
                                        val isToday = (cellDate == today)
                                        val isHoliday = publicHolidayDaysInMonth.contains(dayNum)
                                        val isHeritage = heritageDaysInMonth.contains(dayNum)

                                        val cellBg = when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> Color(0xFF00796B) // Teal for CURRENT DAY
                                            isHoliday -> Color(0xFFD32F2F) // Coral Red for PUBLIC HOLIDAY
                                            isHeritage -> HeritageGoldDark // Gold/Amber for ARCHIVE & HERITAGE DAY
                                            hasEvent -> MaterialTheme.colorScheme.primaryContainer
                                            else -> Color.Transparent
                                        }

                                        val cellTextColor = when {
                                            isSelected || isToday || isHoliday || isHeritage -> Color.White
                                            hasEvent -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(cellBg)
                                                .clickable {
                                                    selectedDate = if (selectedDate == cellDate) null else cellDate
                                                }
                                                .testTag("calendar_grid_day_$dayNum"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontWeight = if (hasEvent || isSelected || isToday || isHoliday || isHeritage) FontWeight.Bold else FontWeight.Normal
                                                    ),
                                                    color = cellTextColor
                                                )
                                                if (hasEvent || isToday || isHoliday || isHeritage) {
                                                    val dotColor = when {
                                                        isToday -> Color(0xFF80CBC4)
                                                        isHoliday -> Color(0xFFFFCDD2)
                                                        isHeritage -> HeritageGold
                                                        isSelected -> HeritageGold
                                                        else -> HeritageGoldDark
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(dotColor)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.size(36.dp))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Calendar Color Legend
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF00796B)))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Vandaag", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFD32F2F)))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Officiële Feestdag", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Evenement", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
                            }
                        }
                    }
                }

                // Interactive Horizontal Day Ribbon / Timeline Strip (Haftalık Görünüm)
                LazyRow(
                    state = weekRowState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().testTag("agenda_week_row")
                ) {
                    // "All Days" pill
                    item(key = "agenda_day_all_item") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selectedDate == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clickable { selectedDate = null }
                                .testTag("agenda_day_all")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "ALLE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selectedDate == null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Dagen",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = if (selectedDate == null) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Days of current selected month centered around today
                    val daysInSelectedMonth = currentYearMonth.lengthOfMonth()
                    items(daysInSelectedMonth, key = { it + 1 }) { index ->
                        val dayNum = index + 1
                        val date = currentYearMonth.atDay(dayNum)
                        val isToday = (date == today)
                        val isSelected = (selectedDate == date)
                        val hasEvent = eventDaysInSelectedMonth.contains(dayNum)
                        val isHoliday = publicHolidayDaysInMonth.contains(dayNum)
                        val isHeritage = heritageDaysInMonth.contains(dayNum)
                        val weekdayLabel = date.format(DateTimeFormatter.ofPattern("EEE", Locale("nl"))).uppercase().take(2)

                        val chipBg = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isToday -> Color(0xFF00796B) // Teal for CURRENT DAY
                            isHoliday -> Color(0xFFD32F2F) // Coral Red
                            isHeritage -> HeritageGoldDark
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }

                        val textColor = when {
                            isSelected || isToday || isHoliday || isHeritage -> Color.White
                            else -> MaterialTheme.colorScheme.onSurface
                        }

                        val subTextColor = when {
                            isSelected || isToday || isHoliday || isHeritage -> Color.White.copy(alpha = 0.85f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = chipBg,
                            border = if (isToday && !isSelected) {
                                BorderStroke(1.5.dp, Color(0xFF80CBC4))
                            } else if (hasEvent && !isSelected) {
                                BorderStroke(1.dp, HeritageGoldDark.copy(alpha = 0.6f))
                            } else null,
                            modifier = Modifier
                                .clickable {
                                    selectedDate = if (selectedDate == date) null else date
                                }
                                .testTag(if (isToday) "agenda_day_today" else "agenda_day_chip_$dayNum")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (isToday) "VANDAAG" else weekdayLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = if (isToday) 9.sp else 10.sp,
                                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = subTextColor
                                )
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = textColor
                                )
                                val dotColor = when {
                                    isToday -> Color(0xFF80CBC4)
                                    isHoliday -> Color(0xFFFFCDD2)
                                    isHeritage -> HeritageGold
                                    isSelected -> Color.White
                                    hasEvent -> HeritageGold
                                    else -> Color.Transparent
                                }
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Search Bar & Filter Chips
    item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = searchEventQuery,
                    onValueChange = { searchEventQuery = it },
                    placeholder = { Text("Zoek op bijeenkomst, spreker of onderwerp…", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchEventQuery.isNotEmpty()) {
                            IconButton(onClick = { searchEventQuery = "" }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "Wissen", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .searchKeyboardNavigation(
                            focusManager = focusManager,
                            onDown = {
                                coroutineScope.launch {
                                    listState.scrollBy(220f)
                                }
                            }
                        )
                        .testTag("agenda_search_input")
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Timeframe Filter (Aankomend vs Afgelopen)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(timeOptions) { opt ->
                        FilterChip(
                            selected = timeFilter == opt,
                            onClick = { timeFilter = opt },
                            label = { Text(opt, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("agenda_time_filter_$opt")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Category Filter Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filterOptions) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }
        }

        // Active Date Filter Status Banner
        if (selectedDate != null) {
            item {
                val dateFormatted = selectedDate?.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("nl")))
                val isTodayBanner = (selectedDate == today)
                Surface(
                    color = if (isTodayBanner) Color(0xFF00796B).copy(alpha = 0.12f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth().testTag("active_date_filter_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isTodayBanner) {
                                Surface(
                                    color = Color(0xFF00796B),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Text(
                                        text = "VANDAAG",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Gefilterd op: $dateFormatted (${filteredEvents.size} bijeenkomst${if (filteredEvents.size != 1) "en" else ""})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(onClick = { selectedDate = null }) {
                            Text("Toon alles", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // Officiële feestdagen en erfgoeddagen in de feed
        if (filteredSpecialDays.isNotEmpty()) {
            items(filteredSpecialDays, key = { it.id }) { sDay ->
                SpecialCalendarDayCard(
                    specialDay = sDay,
                    onOpenUrl = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(sDay.sourceUrl))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            android.util.Log.e("AgendaScreen", "Cannot open URL: ${sDay.sourceUrl}", e)
                        }
                    }
                )
            }
        }

        // Calendar-Style Events List
        if (filteredEvents.isEmpty() && filteredSpecialDays.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val emptyMessage = if (selectedDate != null) {
                            "Geen bijeenkomsten of bijzondere dagen gepland op ${selectedDate?.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("nl")))}."
                        } else {
                            "Geen bijeenkomsten of bijzondere dagen gevonden voor de gekozen filters."
                        }
                        Text(
                            text = emptyMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            selectedCategory = "Alle"
                            timeFilter = "Alle"
                            selectedDate = null
                            searchEventQuery = ""
                        }) {
                            Text(if (selectedDate != null) "Toon hele maand" else "Filters resetten")
                        }
                    }
                }
            }
        } else {
            items(filteredEvents, key = { it.id }) { event ->
                val isSaved = savedIds.contains(event.id)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    CalendarStyleEventCard(
                        event = event,
                        isSaved = isSaved,
                        onToggleSave = { viewModel.toggleSaveEvent(event, isSaved) },
                        onViewDetails = { viewingEventDetails = event },
                        onAddToCalendar = {
                            val intent = Intent(Intent.ACTION_INSERT).apply {
                                data = CalendarContract.Events.CONTENT_URI
                                putExtra(CalendarContract.Events.TITLE, event.title)
                                putExtra(CalendarContract.Events.DESCRIPTION, "Organisator: ${event.organizer}\nSprekers: ${event.speakers}\nBron: ${event.sourceUrl}")
                                putExtra(CalendarContract.Events.EVENT_LOCATION, event.locationOrOnline)
                                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startTimestamp)
                                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endTimestamp)
                            }
                            if (intent.resolveActivity(context.packageManager) != null) {
                                context.startActivity(intent)
                            }
                        },
                        onOpenSource = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(event.sourceUrl))
                            context.startActivity(intent)
                        }
                    )
                }
            }
        }
    }

    // Comprehensive Event Program / Meeting Itinerary Dialog
    viewingEventDetails?.let { event ->
        EventProgramModal(
            event = event,
            statusNotice = statusNotice,
            onClose = { viewingEventDetails = null },
            onAddToCalendar = {
                val intent = Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, event.title)
                    putExtra(CalendarContract.Events.DESCRIPTION, "Organisator: ${event.organizer}\nSprekers: ${event.speakers}\nBron: ${event.sourceUrl}")
                    putExtra(CalendarContract.Events.EVENT_LOCATION, event.locationOrOnline)
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startTimestamp)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endTimestamp)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                }
            },
            onShare = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, event.title)
                    putExtra(Intent.EXTRA_TEXT, "${event.title}\nDatum: ${event.dateDisplay} (${event.timeDisplay})\nLocatie: ${event.locationOrOnline}\nMeer info: ${event.sourceUrl}")
                }
                context.startActivity(Intent.createChooser(shareIntent, "Deel bijeenkomst"))
            },
            onOpenSource = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(event.sourceUrl))
                context.startActivity(intent)
            }
        )
    }
}

/**
 * Calendar-style event card featuring a prominent calendar date badge,
 * format indicator, schedule information, and direct actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarStyleEventCard(
    event: EventItem,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onViewDetails: () -> Unit,
    onAddToCalendar: () -> Unit,
    onOpenSource: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onViewDetails() }
            .testTag("calendar_event_card_${event.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            val eventLocalDate = event.toLocalDate()
            val localeNl = Locale("nl")
            val monthText = eventLocalDate.format(DateTimeFormatter.ofPattern("LLL", localeNl)).uppercase()
            val weekdayText = eventLocalDate.format(DateTimeFormatter.ofPattern("EEE", localeNl)).uppercase().take(2)
            val dayText = eventLocalDate.dayOfMonth.toString()
            val dayMonthBadge = event.formatDayMonth()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Calendar Date Badge (Left column) - dynamically calculated from event date
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = CardDefaults.outlinedCardBorder(),
                    modifier = Modifier.width(62.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Month Header of the badge
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = monthText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }

                        // Day Number
                        Text(
                            text = dayText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 2.dp)
                        )

                        // Weekday
                        Text(
                            text = weekdayText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Event Content (Right column)
                Column(modifier = Modifier.weight(1f)) {
                    // Category & Format Tags
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = event.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "📅 $dayMonthBadge",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (event.isOnline) Icons.Default.VideoCameraFront else Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = HeritageGoldDark,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = event.meetingFormat,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (event.endTimestamp < System.currentTimeMillis()) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "AFGELOPEN",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Bookmark Save button
                        IconButton(
                            onClick = onToggleSave,
                            modifier = Modifier.size(28.dp).testTag("btn_save_event_${event.id}")
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (isSaved) "Opgeslagen" else "Bewaar",
                                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Title
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Organizer
                    Text(
                        text = "Georganiseerd door: ${event.organizer}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (event.speakers.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = HeritageGoldDark
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = event.speakers,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Time and Location details
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = HeritageGoldDark
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = event.timeDisplay,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = HeritageGoldDark
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = event.locationOrOnline,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(8.dp))

            // Action Buttons: 2 utility actions + 1 full-width primary registration button
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // In Agenda (Calendar Intent)
                    OutlinedButton(
                        onClick = onAddToCalendar,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_in_agenda_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "In agenda",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    // Programma / Details
                    OutlinedButton(
                        onClick = onViewDetails,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_details_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Programma",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Aanmelden bij organisator (Full-width clean button with icon preventing text wrapping)
                Button(
                    onClick = onOpenSource,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_signup_${event.id}")
                ) {
                    Text(
                        text = "Aanmelden bij organisator",
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

/**
 * Modal showing full itinerary and meeting agenda details.
 */
@Composable
fun EventProgramModal(
    event: EventItem,
    statusNotice: String? = null,
    onClose: () -> Unit,
    onAddToCalendar: () -> Unit,
    onShare: () -> Unit,
    onOpenSource: () -> Unit
) {
    val dayMonthBadge = event.formatDayMonth()
    val fullDateDisplay = event.formatFullDate()

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column {
                ArchiefToastBanner(
                    message = statusNotice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = event.category.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "📅 $dayMonthBadge",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row {
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Deel bijeenkomst",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        TextButton(onClick = onClose) { Text("Sluiten") }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            val modalScrollState = rememberScrollState()
            val modalScope = rememberCoroutineScope()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(modalScrollState)
                    .mouseDragScroll(modalScrollState, modalScope),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Key metadata card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "📅 Datum: $fullDateDisplay ($dayMonthBadge)",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "⏰ Tijd: ${event.timeDisplay} (${event.timeZone})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "📍 Locatie: ${event.locationOrOnline} (${event.meetingFormat})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "🏛️ Organisatie: ${event.organizer}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (event.speakers.isNotBlank()) {
                            Text(
                                text = "🎙️ Sprekers: ${event.speakers}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "💶 Kosten: ${event.price}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "📝 Aanmelden uiterlijk: ${event.registrationDeadline}",
                            style = MaterialTheme.typography.bodySmall.copy(color = HeritageGoldDark)
                        )
                    }
                }

                // Agenda Itinerary Timeline
                if (event.programSchedule.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Dagschema & Programmaonderdelen:",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    event.programSchedule.forEach { scheduleItem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .padding(top = 6.dp)
                                    .clip(CircleShape)
                                    .background(HeritageGoldDark)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = scheduleItem,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Laatst gecontroleerd door de redactie: ${event.lastVerifiedDate}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAddToCalendar) {
                    Icon(
                        imageVector = Icons.Default.Event,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("In agenda")
                }
                Button(onClick = onOpenSource) {
                    Text("Naar website")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    )
}

/**
 * Distinctive, elegant card for Official Public Holidays and Archival/Heritage Days.
 */
@Composable
fun SpecialCalendarDayCard(
    specialDay: SpecialCalendarDay,
    onOpenUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isHoliday = specialDay.category == SpecialDayCategory.PUBLIC_HOLIDAY
    val accentColor = if (isHoliday) Color(0xFFD32F2F) else Color(0xFFD97706)
    val icon = if (isHoliday) Icons.Default.Celebration else Icons.Default.AccountBalance

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = CardDefaults.outlinedCardBorder(),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("special_day_card_${specialDay.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accentColor.copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = specialDay.categoryLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = accentColor
                        )
                    }
                }

                Text(
                    text = "${specialDay.dayNumber} ${specialDay.monthDisplay} ${specialDay.yearMonth.year} (${specialDay.weekdayDisplay})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = specialDay.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 24.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = specialDay.description,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bron: ${specialDay.officialAuthority}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TextButton(
                    onClick = onOpenUrl,
                    modifier = Modifier.testTag("btn_special_day_source_${specialDay.id}")
                ) {
                    Text(
                        text = "Meer info",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

