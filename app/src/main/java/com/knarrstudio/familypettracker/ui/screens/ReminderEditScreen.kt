@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.knarrstudio.familypettracker.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.Reminder
import com.knarrstudio.familypettracker.data.ReminderKind
import com.knarrstudio.familypettracker.data.Repeat
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.BackTopBar
import com.knarrstudio.familypettracker.ui.components.ChipChoice
import com.knarrstudio.familypettracker.ui.components.ConfirmDeleteDialog
import com.knarrstudio.familypettracker.ui.components.Labeled
import com.knarrstudio.familypettracker.ui.components.MemberPicker
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ReminderEditScreen(vm: AppViewModel, reminderId: String?, epochDay: Long?, initialPetId: String? = null, onDone: () -> Unit) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val pets by vm.pets.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()

    var loaded by rememberSaveable { mutableStateOf(reminderId == null) }
    var existing by remember { mutableStateOf<Reminder?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(ReminderKind.MEDICATION) }
    var petId by rememberSaveable { mutableStateOf(initialPetId) }
    var date by rememberSaveable { mutableStateOf(epochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()) }
    var time by rememberSaveable { mutableStateOf(LocalTime.of(8, 0)) }
    var repeat by rememberSaveable { mutableStateOf(Repeat.NONE) }
    var assignee by rememberSaveable { mutableStateOf<String?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var active by rememberSaveable { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(reminderId) {
        if (reminderId != null) {
            val r = vm.dao.reminderById(reminderId)
            existing = r
            if (!loaded && r != null) {
                val at = Instant.ofEpochMilli(r.timeMillis).atZone(zone)
                title = r.title
                kind = ReminderKind.from(r.kind)
                petId = r.petId
                date = at.toLocalDate()
                time = at.toLocalTime().withSecond(0).withNano(0)
                repeat = Repeat.from(r.repeat)
                assignee = r.assignedMemberId
                notes = r.notes
                active = r.active
            }
            loaded = true
        }
    }

    Scaffold(
        topBar = {
            BackTopBar(if (reminderId == null) "New reminder" else "Edit reminder", onBack = onDone) {
                if (existing != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete reminder")
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Labeled("Type") {
                ChipChoice(ReminderKind.entries, kind, { "${it.emoji} ${it.label}" }) { kind = it }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = {
                    Text(
                        when (kind) {
                            ReminderKind.MEDICATION -> "Medicine and dose"
                            ReminderKind.APPOINTMENT -> "Appointment (vet, groomer...)"
                            ReminderKind.FEEDING -> "Which meal"
                            ReminderKind.OTHER -> "What to remember"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (pets.isNotEmpty()) {
                Labeled("Pet") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pets.forEach { p ->
                            FilterChip(
                                selected = p.id == petId,
                                onClick = { petId = if (p.id == petId) null else p.id },
                                label = { Text(p.name) },
                            )
                        }
                    }
                }
            }
            Labeled("When") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        DatePickerDialog(
                            context,
                            { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                            date.year,
                            date.monthValue - 1,
                            date.dayOfMonth,
                        ).show()
                    }) { Text(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))) }
                    OutlinedButton(onClick = {
                        TimePickerDialog(
                            context,
                            { _, h, min -> time = LocalTime.of(h, min) },
                            time.hour,
                            time.minute,
                            DateFormat.is24HourFormat(context),
                        ).show()
                    }) { Text(time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))) }
                }
            }
            Labeled("Repeat") {
                ChipChoice(Repeat.entries, repeat, { it.label }) { repeat = it }
            }
            Labeled("Whose job?") { MemberPicker(members, assignee) { assignee = it } }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Reminder on", modifier = Modifier.weight(1f))
                Switch(checked = active, onCheckedChange = { active = it })
            }
            Button(
                enabled = title.isNotBlank() && loaded,
                onClick = {
                    val millis = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
                    val base = existing ?: Reminder(title = title.trim(), kind = kind.name, timeMillis = millis)
                    vm.saveReminder(
                        base.copy(
                            title = title.trim(),
                            kind = kind.name,
                            petId = petId,
                            timeMillis = millis,
                            repeat = repeat.name,
                            assignedMemberId = assignee,
                            notes = notes.trim(),
                            active = active,
                        )
                    )
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }

    val r = existing
    if (confirmDelete && r != null) {
        ConfirmDeleteDialog(
            what = "\"${r.title}\"",
            onConfirm = {
                vm.deleteReminder(r)
                onDone()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
