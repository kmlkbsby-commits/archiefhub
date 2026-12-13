package com.example.ui.agenda

import android.content.Intent
import android.provider.CalendarContract
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoCameraFront
import com.example.data.model.EventLogEntry
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.EventItem
import com.example.data.model.SpecialCalendarDay
import com.example.data.model.SpecialDayCategory
import com.example.ui.components.AdaptiveText
import com.example.ui.components.ArchiefToastBanner
import com.example.ui.components.ArchiefWideDialog
import com.example.ui.components.UgcTermsAcceptanceDialog
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.mouseDragScroll
import com.example.ui.components.searchKeyboardNavigation
import com.example.ui.theme.HeritageGold
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings
import com.example.util.LocalizedDateFormatter
import com.example.util.ShareUtil
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class CalendarViewMode {
    WEEKLY,
    MONTHLY
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgendaScreen(
    viewModel: ArchiefViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val savedIds = remember(savedItems) { savedItems.map { it.id }.toSet() }
    val eventLogs by viewModel.eventLogs.collectAsStateWithLifecycle()
    val eventLogsById = remember(eventLogs) { eventLogs.associateBy { it.eventId } }
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val statusNotice by viewModel.statusNotice.collectAsStateWithLifecycle()

    val lang = preferences.selectedLanguageCode
    val strings = AppStrings.get(lang)

    var today by remember { mutableStateOf(LocalDate.now()) }
    var currentYearMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(today) }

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

    var selectedCategory by remember { mutableStateOf("ALL") }
    var timeFilter by remember { mutableStateOf("ALL") } // "ALL", "UPCOMING", "PAST"
    var calendarViewMode by remember { mutableStateOf(CalendarViewMode.WEEKLY) }
    var searchEventQuery by remember { mutableStateOf("") }
    var viewingEventDetails by remember { mutableStateOf<EventItem?>(null) }
    var showTermsForEventLog by remember { mutableStateOf(false) }
    var pendingEventLogPayload by remember { mutableStateOf<Pair<EventItem, Triple<String, String, String>>?>(null) }

    BackHandler(enabled = calendarViewMode == CalendarViewMode.MONTHLY && viewingEventDetails == null) {
        calendarViewMode = CalendarViewMode.WEEKLY
    }

    val filterOptions = remember { listOf("ALL", "Bijeenkomst", "Congres", "Seminar", "Webinar", "Cursus") }

    val allEvents = viewModel.repository.events
    val isCurrentMonth = currentYearMonth == YearMonth.from(today)

    val eventDatesSet = remember(allEvents) {
        allEvents.mapTo(HashSet()) { it.toLocalDate() }
    }

    val filteredEvents = remember(
        allEvents,
        timeFilter,
        selectedCategory,
        selectedDate,
        currentYearMonth,
        today,
        searchEventQuery
    ) {
        val now = System.currentTimeMillis()
        allEvents.filter { event ->
            val eventDate = event.toLocalDate()
            val matchesTime = when (timeFilter) {
                "UPCOMING" -> event.endTimestamp >= now
                "PAST" -> event.endTimestamp < now
                else -> true
            }
            val matchesCategory = selectedCategory == "ALL" || event.category.equals(selectedCategory, ignoreCase = true)
            val matchesDate = if (selectedDate != null) {
                eventDate == selectedDate
            } else {
                if (isCurrentMonth) {
                    (eventDate.year == currentYearMonth.year && eventDate.month == currentYearMonth.month) ||
                        (eventDate >= today && eventDate <= today.plusDays(30))
                } else {
                    eventDate.year == currentYearMonth.year && eventDate.month == currentYearMonth.month
                }
            }
            val matchesSearch = searchEventQuery.isBlank() ||
                event.title.contains(searchEventQuery, ignoreCase = true) ||
                event.organizer.contains(searchEventQuery, ignoreCase = true) ||
                event.speakers.contains(searchEventQuery, ignoreCase = true) ||
                event.locationOrOnline.contains(searchEventQuery, ignoreCase = true)

            matchesTime && matchesCategory && matchesDate && matchesSearch
        }.sortedWith(
            compareBy<EventItem> { event ->
                val eDate = event.toLocalDate()
                if (eDate >= today) 0 else 1
            }.thenBy { event ->
                event.startTimestamp
            }
        )
    }

    val eventDaysInSelectedMonth = remember(allEvents, currentYearMonth) {
        allEvents.mapNotNull { event ->
            val eventDate = event.toLocalDate()
            if (eventDate.year == currentYearMonth.year && eventDate.month == currentYearMonth.month) {
                eventDate.dayOfMonth
            } else null
        }.toSet()
    }

    val allSpecialDays = viewModel.repository.specialCalendarDays
    val holidayDatesSet = remember(allSpecialDays) {
        allSpecialDays
            .filter { it.category == SpecialDayCategory.PUBLIC_HOLIDAY }
            .mapTo(HashSet()) { it.toLocalDate() }
    }

    val monthSpecialDays = remember(allSpecialDays, currentYearMonth) {
        allSpecialDays.filter { specialDay ->
            specialDay.yearMonth.year == currentYearMonth.year && specialDay.yearMonth.month == currentYearMonth.month
        }
    }

    val publicHolidayDaysInMonth = remember(monthSpecialDays) {
        monthSpecialDays
            .filter { it.category == SpecialDayCategory.PUBLIC_HOLIDAY }
            .map { it.dayNumber }
            .toSet()
    }

    val filteredSpecialDays = remember(monthSpecialDays, selectedDate, searchEventQuery) {
        monthSpecialDays.filter { specialDay ->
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
    }

    val listState = rememberLazyListState()
    val weekRowState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val ribbonDates = remember(currentYearMonth, today) {
        val daysInMonth = currentYearMonth.lengthOfMonth()
        val monthDates = (1..daysInMonth).map { currentYearMonth.atDay(it) }
        if (currentYearMonth == YearMonth.from(today)) {
            val nextMonth = currentYearMonth.plusMonths(1)
            val nextDates = (1..10).map { nextMonth.atDay(it) }
            monthDates + nextDates
        } else {
            monthDates
        }
    }

    LaunchedEffect(today, currentYearMonth) {
        if (isCurrentMonth) {
            val targetIndex = maxOf(0, today.dayOfMonth - 2)
            weekRowState.animateScrollToItem(targetIndex)
        } else {
            weekRowState.scrollToItem(0)
        }
    }

    fun launchAddToCalendar(event: EventItem) {
        try {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, event.title)
                putExtra(
                    CalendarContract.Events.DESCRIPTION,
                    "${strings.organizerLabel} ${event.organizer}\n${strings.speakersLabel} ${event.speakers}\n${event.sourceUrl}"
                )
                putExtra(CalendarContract.Events.EVENT_LOCATION, event.locationOrOnline)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startTimestamp)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endTimestamp)
            }
            context.startActivity(intent)
            viewModel.postNotice(strings.calendarOpenedNotice)
        } catch (_: Exception) {
            viewModel.postNotice(strings.calendarUnavailableError)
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
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AdaptiveText(
                                text = LocalizedDateFormatter.formatYearMonth(currentYearMonth, lang),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                minFontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    currentYearMonth = currentYearMonth.minusMonths(1)
                                    selectedDate = null
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_prev_month")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.prevMonthCd,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    currentYearMonth = currentYearMonth.plusMonths(1)
                                    selectedDate = null
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_next_month")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = strings.nextMonthCd,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!isCurrentMonth || selectedDate != today) {
                            FilledTonalButton(
                                onClick = {
                                    currentYearMonth = YearMonth.from(today)
                                    selectedDate = today
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("btn_today_jump")
                            ) {
                                Text(
                                    text = strings.todayLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (calendarViewMode == CalendarViewMode.MONTHLY) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable {
                                    calendarViewMode = if (calendarViewMode == CalendarViewMode.WEEKLY) {
                                        CalendarViewMode.MONTHLY
                                    } else {
                                        CalendarViewMode.WEEKLY
                                    }
                                }
                                .testTag("btn_toggle_calendar_expand")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (calendarViewMode == CalendarViewMode.MONTHLY) strings.weekOverview else strings.monthOverview,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = if (calendarViewMode == CalendarViewMode.MONTHLY) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (calendarViewMode == CalendarViewMode.MONTHLY) {
                                        Icons.Default.KeyboardArrowUp
                                    } else {
                                        Icons.Default.KeyboardArrowDown
                                    },
                                    contentDescription = null,
                                    tint = if (calendarViewMode == CalendarViewMode.MONTHLY) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (calendarViewMode == CalendarViewMode.MONTHLY) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("agenda_month_grid")
                        ) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                LocalizedDateFormatter.getWeekdayHeaders(lang).forEach { dayLabel ->
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val daysCount = currentYearMonth.lengthOfMonth()
                            val firstDayOfWeek = currentYearMonth.atDay(1).dayOfWeek.value
                            val startOffset = firstDayOfWeek - 1
                            val totalCells = ((daysCount + startOffset + 6) / 7) * 7

                            for (week in 0 until totalCells / 7) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                ) {
                                    for (dayIndex in 0..6) {
                                        val cellNumber = week * 7 + dayIndex
                                        val dayNum = cellNumber - startOffset + 1
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (dayNum in 1..daysCount) {
                                                val cellDate = currentYearMonth.atDay(dayNum)
                                                val hasEvent = eventDaysInSelectedMonth.contains(dayNum)
                                                val isSelected = selectedDate == cellDate
                                                val isToday = (cellDate == today)
                                                val isHoliday = publicHolidayDaysInMonth.contains(dayNum)

                                                val cellBg = when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> Color(0xFF00796B)
                                                    isHoliday -> Color(0xFFD32F2F)
                                                    hasEvent -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> Color.Transparent
                                                }

                                                val cellTextColor = when {
                                                    isSelected || isToday || isHoliday -> Color.White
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
                                                                fontWeight = if (hasEvent || isSelected || isToday || isHoliday) {
                                                                    FontWeight.Bold
                                                                } else {
                                                                    FontWeight.Normal
                                                                }
                                                            ),
                                                            color = cellTextColor
                                                        )
                                                        if (hasEvent || isToday || isHoliday) {
                                                            val dotColor = when {
                                                                isToday -> Color(0xFF80CBC4)
                                                                isHoliday -> Color(0xFFFFCDD2)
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
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF00796B)))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.calendarLegendToday, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFD32F2F)))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.calendarLegendHoliday, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.calendarLegendEvent, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp))
                                }
                            }
                        }
                    } else {
                        LazyRow(
                            state = weekRowState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("agenda_week_row")
                        ) {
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
                                            text = strings.allCategories.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selectedDate == null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = strings.eventsPlural,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = if (selectedDate == null) {
                                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }

                            items(ribbonDates, key = { it.toString() }) { date ->
                                val dayNum = date.dayOfMonth
                                val isToday = (date == today)
                                val isSelected = (selectedDate == date)
                                val hasEvent = eventDatesSet.contains(date)
                                val isHoliday = holidayDatesSet.contains(date)
                                val isDifferentMonth = date.month != currentYearMonth.month
                                val weekdayLabel = if (isDifferentMonth) {
                                    "${LocalizedDateFormatter.getMonthAbbr(date.monthValue, lang)} $dayNum"
                                } else {
                                    LocalizedDateFormatter.getWeekdayAbbr(date, lang)
                                }

                                val chipBg = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isToday -> Color(0xFF00796B)
                                    isHoliday -> Color(0xFFD32F2F)
                                    isDifferentMonth -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }

                                val textColor = when {
                                    isSelected || isToday || isHoliday -> Color.White
                                    else -> MaterialTheme.colorScheme.onSurface
                                }

                                val subTextColor = when {
                                    isSelected || isToday || isHoliday -> Color.White.copy(alpha = 0.85f)
                                    isDifferentMonth -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = chipBg,
                                    border = when {
                                        isToday && !isSelected -> BorderStroke(2.dp, Color(0xFF80CBC4))
                                        isSelected -> BorderStroke(1.5.dp, HeritageGold)
                                        hasEvent && !isSelected -> BorderStroke(1.dp, HeritageGoldDark.copy(alpha = 0.7f))
                                        isDifferentMonth -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        else -> null
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 54.dp)
                                        .clickable {
                                            if (selectedDate == date) {
                                                selectedDate = null
                                            } else {
                                                selectedDate = date
                                                if (isDifferentMonth) {
                                                    currentYearMonth = YearMonth.from(date)
                                                }
                                            }
                                        }
                                        .testTag(if (isToday) "agenda_day_today" else "agenda_day_chip_${date.monthValue}_$dayNum")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        AdaptiveText(
                                            text = if (isToday) strings.todayUpper else weekdayLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = if (isToday) 9.sp else 10.sp,
                                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = subTextColor,
                                            maxLines = 1,
                                            minFontSize = 8.sp,
                                            softWrap = false
                                        )
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = textColor
                                        )
                                        val dotColor = when {
                                            isToday -> Color(0xFF80CBC4)
                                            isHoliday -> Color(0xFFFFCDD2)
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
                    placeholder = { Text(strings.searchHintDiscover, style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchEventQuery.isNotEmpty()) {
                            IconButton(onClick = { searchEventQuery = "" }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = strings.clearAll, modifier = Modifier.size(16.dp))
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
                                coroutineScope.launch { listState.scrollBy(220f) }
                            }
                        )
                        .testTag("agenda_search_input")
                )

                var showTimeMenu by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        FilterChip(
                            selected = timeFilter != "ALL",
                            onClick = { showTimeMenu = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = when (timeFilter) {
                                        "UPCOMING" -> strings.upcomingChip
                                        "PAST" -> strings.allEventsChip
                                        else -> strings.allEventsChip
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("agenda_time_filter_dropdown")
                        )

                        DropdownMenu(
                            expanded = showTimeMenu,
                            onDismissRequest = { showTimeMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.allEventsChip) },
                                onClick = { timeFilter = "ALL"; showTimeMenu = false },
                                leadingIcon = {
                                    if (timeFilter == "ALL") {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                modifier = Modifier.testTag("agenda_time_filter_ALL")
                            )
                            DropdownMenuItem(
                                text = { Text(strings.upcomingChip) },
                                onClick = { timeFilter = "UPCOMING"; showTimeMenu = false },
                                leadingIcon = {
                                    if (timeFilter == "UPCOMING") {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                modifier = Modifier.testTag("agenda_time_filter_UPCOMING")
                            )
                            DropdownMenuItem(
                                text = { Text(strings.showAll) },
                                onClick = { timeFilter = "PAST"; showTimeMenu = false },
                                leadingIcon = {
                                    if (timeFilter == "PAST") {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                modifier = Modifier.testTag("agenda_time_filter_PAST")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    Spacer(modifier = Modifier.width(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filterOptions) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = {
                                    Text(
                                        text = if (cat == "ALL") strings.allTypesChip else strings.localizeEventType(cat),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("agenda_category_filter_$cat")
                            )
                        }
                    }
                }
            }
        }

        if (selectedDate != null) {
            item {
                val dateFormatted = LocalizedDateFormatter.formatFullDate(selectedDate!!, lang)
                val isTodayBanner = (selectedDate == today)
                Surface(
                    color = if (isTodayBanner) Color(0xFF00796B).copy(alpha = 0.12f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_date_filter_banner")
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isTodayBanner) {
                                Surface(
                                    color = Color(0xFF00796B),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Text(
                                        text = strings.todayUpper,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                text = "${strings.filteredByPrefix} $dateFormatted (${strings.eventsCountLabel(filteredEvents.size)})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { selectedDate = null }
                                .testTag("btn_reset_date_filter")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = strings.showAll,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredSpecialDays.isNotEmpty()) {
            items(filteredSpecialDays, key = { it.id }) { sDay ->
                SpecialCalendarDayCard(
                    specialDay = sDay,
                    languageCode = lang,
                    onOpenUrl = { viewModel.openSecureLink(context, sDay.sourceUrl) }
                )
            }
        }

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
                            "${strings.noEventsFiltered} (${LocalizedDateFormatter.formatFullDate(selectedDate!!, lang)})"
                        } else {
                            strings.noEventsFiltered
                        }
                        Text(
                            text = emptyMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                selectedCategory = "ALL"
                                timeFilter = "ALL"
                                selectedDate = null
                                searchEventQuery = ""
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(if (selectedDate != null) strings.showAll else strings.clearFilters)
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
                    val existingLog = eventLogsById[event.id]
                    val hasLog = existingLog != null && (
                        existingLog.notes.isNotBlank() ||
                            existingLog.keyTakeaways.isNotBlank() ||
                            existingLog.actionItems.isNotBlank()
                        )
                    CalendarStyleEventCard(
                        event = event,
                        isSaved = isSaved,
                        hasLog = hasLog,
                        languageCode = lang,
                        onToggleSave = { viewModel.toggleSaveEvent(event, isSaved) },
                        onViewDetails = {
                            viewModel.recordViewed(event.id, "EVENT", event.title, event.organizer)
                            viewingEventDetails = event
                        },
                        onAddToCalendar = { launchAddToCalendar(event) },
                        onOpenSource = { viewModel.openSecureLink(context, event.sourceUrl) }
                    )
                }
            }
        }
    }

    viewingEventDetails?.let { event ->
        EventProgramModal(
            event = event,
            languageCode = lang,
            statusNotice = statusNotice,
            existingLog = eventLogsById[event.id],
            isCloudSynced = firebaseUser != null,
            onSaveLog = { notes, takeaways, actionItems ->
                if (!preferences.hasAcceptedCurrentTerms) {
                    pendingEventLogPayload = event to Triple(notes, takeaways, actionItems)
                    showTermsForEventLog = true
                } else {
                    viewModel.saveEventLog(event, notes, takeaways, actionItems)
                }
            },
            onDeleteLog = {
                viewModel.deleteEventLog(event.id)
            },
            onClose = { viewingEventDetails = null },
            onAddToCalendar = { launchAddToCalendar(event) },
            onShare = {
                val shared = ShareUtil.shareArchiveItem(
                    context = context,
                    title = event.title,
                    sourceName = event.organizer,
                    summary = "${event.formatFullDate(lang)} (${event.timeDisplay}) • ${event.locationOrOnline}",
                    url = event.sourceUrl,
                    languageCode = lang
                )
                if (!shared) {
                    viewModel.postNotice(strings.shareUnavailableNotice)
                }
            },
            onOpenSource = { viewModel.openSecureLink(context, event.sourceUrl) }
        )
    }

    if (showTermsForEventLog) {
        UgcTermsAcceptanceDialog(
            strings = strings,
            isCurrentVersionAccepted = preferences.hasAcceptedCurrentTerms,
            acceptedAtEpochMillis = preferences.acceptedTermsAtEpochMillis,
            onConfirm = {
                viewModel.acceptCommunityRules()
                showTermsForEventLog = false
                pendingEventLogPayload?.let { (evt, payload) ->
                    viewModel.saveEventLog(evt, payload.first, payload.second, payload.third)
                }
                pendingEventLogPayload = null
            },
            onDismiss = {
                showTermsForEventLog = false
                pendingEventLogPayload = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarStyleEventCard(
    event: EventItem,
    isSaved: Boolean,
    hasLog: Boolean = false,
    languageCode: String = "nl",
    onToggleSave: () -> Unit,
    onViewDetails: () -> Unit,
    onAddToCalendar: () -> Unit,
    onOpenSource: () -> Unit
) {
    val strings = AppStrings.get(languageCode)
    val eventLocalDate = event.toLocalDate()
    val monthText = event.monthAbbr(languageCode)
    val weekdayText = event.weekdayAbbr(languageCode)
    val dayText = eventLocalDate.dayOfMonth.toString()
    val dayMonthBadge = event.formatDayMonth(languageCode)

    val localizedFormat = when {
        event.isOnline -> strings.eventOnline
        event.meetingFormat.contains("Hybride", ignoreCase = true) || event.meetingFormat.contains("Hybrid", ignoreCase = true) -> strings.eventHybrid
        else -> strings.eventPhysical
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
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

                        Text(
                            text = dayText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 2.dp)
                        )

                        Text(
                            text = weekdayText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = strings.localizeEventType(event.category).uppercase(),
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
                                    text = dayMonthBadge,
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
                                        text = localizedFormat,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (hasLog) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = HeritageGoldDark.copy(alpha = 0.16f),
                                    modifier = Modifier.testTag("event_has_log_badge_${event.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.EditNote,
                                            contentDescription = null,
                                            tint = HeritageGoldDark,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = strings.quality.eventLogBadgeLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = HeritageGoldDark
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = onToggleSave,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_save_event_${event.id}")
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (isSaved) strings.saved else strings.save,
                                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "${strings.organizerLabel} ${event.organizer}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (event.speakers.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(12.dp),
                                tint = HeritageGoldDark
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = event.speakers,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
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

                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(13.dp),
                                tint = HeritageGoldDark
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = event.locationOrOnline,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onAddToCalendar,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_in_agenda_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        AdaptiveText(
                            text = strings.inAgendaAction,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 2,
                            minFontSize = 9.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }

                    OutlinedButton(
                        onClick = onViewDetails,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_details_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        AdaptiveText(
                            text = strings.programAction,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 2,
                            minFontSize = 9.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Button(
                    onClick = onOpenSource,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_signup_${event.id}")
                ) {
                    AdaptiveText(
                        text = strings.registerAtOrganizer,
                        maxLines = 2,
                        minFontSize = 10.5.sp,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventProgramModal(
    event: EventItem,
    languageCode: String = "nl",
    statusNotice: String? = null,
    existingLog: EventLogEntry? = null,
    isCloudSynced: Boolean = false,
    onSaveLog: (notes: String, takeaways: String, actionItems: String) -> Unit = { _, _, _ -> },
    onDeleteLog: () -> Unit = {},
    onClose: () -> Unit,
    onAddToCalendar: () -> Unit,
    onShare: () -> Unit,
    onOpenSource: () -> Unit
) {
    val strings = AppStrings.get(languageCode)
    val dayMonthBadge = event.formatDayMonth(languageCode)
    val fullDateDisplay = event.formatFullDate(languageCode)
    val modalScrollState = rememberScrollState()
    val modalScope = rememberCoroutineScope()

    ArchiefWideDialog(
        onDismissRequest = onClose,
        topBanner = {
            ArchiefToastBanner(
                message = statusNotice,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        },
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = strings.localizeEventType(event.category).uppercase(),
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
                                text = dayMonthBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_share_event_${event.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = strings.share,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.close
                            )
                        }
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
        actions = {
            TextButton(
                onClick = onClose,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(strings.close)
            }
            OutlinedButton(
                onClick = onAddToCalendar,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.inAgendaAction)
            }
            Button(
                onClick = onOpenSource,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(strings.visitWebsite)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(modalScrollState)
                .mouseDragScroll(modalScrollState, modalScope),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$fullDateDisplay (${event.timeDisplay})",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = event.locationOrOnline,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "${strings.organizerLabel} ${event.organizer}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (event.speakers.isNotBlank()) {
                        Text(
                            text = "${strings.speakersLabel} ${event.speakers}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = "${strings.priceLabel} ${event.price}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "${strings.deadlinePrefix} ${event.registrationDeadline}",
                        style = MaterialTheme.typography.bodySmall.copy(color = HeritageGoldDark)
                    )
                }
            }

            if (event.programSchedule.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.programModalTitle,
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
                                .padding(top = 6.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(HeritageGoldDark)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = scheduleItem,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(8.dp))

            // Professional Event Log (Mesleki Günlük)
            val qStrings = strings.quality
            var notesText by remember(event.id, existingLog?.notes) {
                mutableStateOf(existingLog?.notes.orEmpty())
            }
            var takeawaysText by remember(event.id, existingLog?.keyTakeaways) {
                mutableStateOf(existingLog?.keyTakeaways.orEmpty())
            }
            var actionItemsText by remember(event.id, existingLog?.actionItems) {
                mutableStateOf(existingLog?.actionItems.orEmpty())
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(12.dp),
                border = CardDefaults.outlinedCardBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_professional_log_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = qStrings.eventLogSectionTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = if (isCloudSynced) qStrings.eventLogSyncCloudBadge else qStrings.eventLogSyncLocalBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text(qStrings.eventLogNotesLabel, style = MaterialTheme.typography.labelSmall) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("event_log_notes_input")
                    )

                    OutlinedTextField(
                        value = takeawaysText,
                        onValueChange = { takeawaysText = it },
                        label = { Text(qStrings.eventLogTakeawaysLabel, style = MaterialTheme.typography.labelSmall) },
                        minLines = 1,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("event_log_takeaways_input")
                    )

                    OutlinedTextField(
                        value = actionItemsText,
                        onValueChange = { actionItemsText = it },
                        label = { Text(qStrings.eventLogActionItemsLabel, style = MaterialTheme.typography.labelSmall) },
                        minLines = 1,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("event_log_actions_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onSaveLog(notesText, takeawaysText, actionItemsText) },
                            enabled = notesText.isNotBlank() || takeawaysText.isNotBlank() || actionItemsText.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_save_event_log")
                        ) {
                            Text(qStrings.eventLogSaveBtn, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }

                        if (existingLog != null) {
                            OutlinedButton(
                                onClick = {
                                    notesText = ""
                                    takeawaysText = ""
                                    actionItemsText = ""
                                    onDeleteLog()
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("btn_delete_event_log")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = qStrings.eventLogDeleteBtn, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${strings.verifiedCheckPrefix} ${event.lastVerifiedDate}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpecialCalendarDayCard(
    specialDay: SpecialCalendarDay,
    languageCode: String = "nl",
    onOpenUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = AppStrings.get(languageCode)
    val isHoliday = specialDay.category == SpecialDayCategory.PUBLIC_HOLIDAY
    val accentColor = if (isHoliday) Color(0xFFD32F2F) else Color(0xFFD97706)
    val icon = if (isHoliday) Icons.Default.Celebration else Icons.Default.AccountBalance
    val dateFormatted = LocalizedDateFormatter.formatFullDate(specialDay.toLocalDate(), languageCode)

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
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            text = strings.holidayBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = accentColor
                        )
                    }
                }

                Text(
                    text = dateFormatted,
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

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${strings.sourcesLabel} ${specialDay.officialAuthority}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(
                    onClick = onOpenUrl,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("btn_special_day_source_${specialDay.id}")
                ) {
                    Text(
                        text = strings.readMore,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
