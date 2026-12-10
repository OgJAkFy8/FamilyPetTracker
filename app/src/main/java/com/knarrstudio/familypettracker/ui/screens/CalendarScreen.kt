@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.Reminder
import com.knarrstudio.familypettracker.data.ReminderKind
import com.knarrstudio.familypettracker.data.Repeat
import com.knarrstudio.familypettracker.reminders.ReminderScheduler
import com.knarrstudio.familypettracker.ui.components.EmptyState
import com.knarrstudio.familypettracker.util.formatTime
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun CalendarScreen(vm: com.knarrstudio.familypettracker.ui.AppViewModel, onAdd: (Long) -> Unit, onEdit: (String) -> Unit) {
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val pets by vm.pets.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now()) }
    val zone = remember { ZoneId.systemDefault() }
    val now = System.currentTimeMillis()

    val context = LocalContext.current
    fun notificationsAllowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(notificationsAllowed()) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }

    val active = reminders.filter { it.active }
    val dayReminders = active
        .filter { ReminderScheduler.occursOn(it, selected, zone) }
        .sortedBy { Instant.ofEpochMilli(it.timeMillis).atZone(zone).toLocalTime() }
    val paused = reminders.filter { !it.active }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Meds & appointments") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAdd(selected.toEpochDay()) }) {
                Icon(Icons.Filled.Add, contentDescription = "Add reminder")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!allowed) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Reminders can't pop up yet. Allow notifications so you don't miss meds.")
                            Button(onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }) { Text("Allow notifications") }
                        }
                    }
                }
            }
            item { Legend() }
            item {
                MonthGrid(
                    month = month,
                    selected = selected,
                    dotColor = { date ->
                        val statuses = active.filter { ReminderScheduler.occursOn(it, date, zone) }
                            .map { ReminderScheduler.status(it, date, now, zone) }
                        statusDotColor(statuses)
                    },
                    onPrev = { month = month.minusMonths(1) },
                    onNext = { month = month.plusMonths(1) },
                    onSelect = { selected = it },
                )
            }
            item {
                Text(
                    selected.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (dayReminders.isEmpty()) {
                item { EmptyState("📅", "Nothing this day", "Tap + to add a med, vet visit, or feeding reminder.", Modifier.fillMaxWidth().padding(16.dp)) }
            }
            items(dayReminders, key = { it.id }) { r ->
                ReminderRow(
                    r,
                    status = ReminderScheduler.status(r, selected, now, zone),
                    onDone = { done -> vm.setReminderDone(r, ReminderScheduler.occurrenceOn(r, selected, zone), done) },
                    petName = pets.firstOrNull { it.id == r.petId }?.name,
                    memberName = members.firstOrNull { it.id == r.assignedMemberId }?.name,
                    onClick = { onEdit(r.id) },
                )
            }
            if (paused.isNotEmpty()) {
                item { Text("Turned off", style = MaterialTheme.typography.titleSmall) }
                items(paused, key = { "p-" + it.id }) { r ->
                    ReminderRow(
                        r,
                        status = null,
                        onDone = {},
                        petName = pets.firstOrNull { it.id == r.petId }?.name,
                        memberName = members.firstOrNull { it.id == r.assignedMemberId }?.name,
                    ) { onEdit(r.id) }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    dotColor: (LocalDate) -> Color?,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val offset = month.atDay(1).dayOfWeek.value % 7 // Sunday first
    val days = month.lengthOfMonth()
    val rows = (offset + days + 6) / 7
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month") }
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month") }
        }
        Row {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            }
        }
        for (row in 0 until rows) {
            Row {
                for (col in 0 until 7) {
                    val day = row * 7 + col - offset + 1
                    if (day in 1..days) {
                        val date = month.atDay(day)
                        val isSelected = date == selected
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        date == today -> MaterialTheme.colorScheme.primaryContainer
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { onSelect(date) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$day",
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                            val dot = dotColor(date)
                            if (dot != null) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 3.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(dot)
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderRow(
    r: Reminder,
    status: ReminderScheduler.Status?,
    onDone: (Boolean) -> Unit,
    petName: String?,
    memberName: String?,
    onClick: () -> Unit,
) {
    val kind = ReminderKind.from(r.kind)
    val details = listOfNotNull(
        formatTime(r.timeMillis),
        Repeat.from(r.repeat).label,
        petName,
        memberName?.let { "for $it" },
    ).joinToString(" · ")
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(kind.emoji, style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium)
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when (status) {
                    ReminderScheduler.Status.MISSED -> Text("Missed", color = MissedColor, style = MaterialTheme.typography.labelLarge)
                    ReminderScheduler.Status.DONE -> Text("✓ Done", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    else -> Unit
                }
            }
            when (status) {
                ReminderScheduler.Status.MISSED, ReminderScheduler.Status.TODAY, ReminderScheduler.Status.PAST ->
                    androidx.compose.material3.FilledTonalButton(onClick = { onDone(true) }) { Text("Done") }
                ReminderScheduler.Status.DONE ->
                    androidx.compose.material3.TextButton(onClick = { onDone(false) }) { Text("Undo") }
                else -> Unit
            }
        }
    }
}

private val MissedColor = Color(0xFFD32F2F)
private val TodayColor = Color(0xFF1E88E5)
private val TomorrowColor = Color(0xFFFB8C00)

/** Red if anything was missed, then blue for today, orange for tomorrow, grey otherwise. */
@Composable
private fun statusDotColor(statuses: List<ReminderScheduler.Status>): Color? = when {
    statuses.isEmpty() -> null
    ReminderScheduler.Status.MISSED in statuses -> MissedColor
    ReminderScheduler.Status.TODAY in statuses -> TodayColor
    ReminderScheduler.Status.TOMORROW in statuses -> TomorrowColor
    else -> MaterialTheme.colorScheme.outline
}

@Composable
private fun Legend() {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(MissedColor to "Missed", TodayColor to "Today", TomorrowColor to "Tomorrow").forEach { (c, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(c))
                Text(" $label", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** The dot for the Calendar tab: red if a reminder was missed, blue if one is still due today. */
fun calendarBadgeColor(reminders: List<Reminder>, now: Long = System.currentTimeMillis()): Color? {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val active = reminders.filter { it.active }
    return when {
        active.any { ReminderScheduler.hasMissed(it, now, zone) } -> MissedColor
        active.any { ReminderScheduler.occursOn(it, today, zone) && ReminderScheduler.status(it, today, now, zone) == ReminderScheduler.Status.TODAY } -> TodayColor
        else -> null
    }
}
