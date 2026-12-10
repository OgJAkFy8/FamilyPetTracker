@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import com.knarrstudio.familypettracker.data.ReminderKind
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.HealthEvent
import com.knarrstudio.familypettracker.data.HealthType
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.BackTopBar
import com.knarrstudio.familypettracker.ui.components.DateTimeField
import com.knarrstudio.familypettracker.ui.components.Labeled
import com.knarrstudio.familypettracker.ui.components.MemberPicker
import com.knarrstudio.familypettracker.ui.components.PhotoField
import com.knarrstudio.familypettracker.ui.components.Stepper

@Composable
fun LogHealthScreen(vm: AppViewModel, petId: String, onDone: () -> Unit) {
    val pet by remember(petId) { vm.dao.observePet(petId) }.collectAsStateWithLifecycle(initialValue = null)
    val members by vm.members.collectAsStateWithLifecycle()
    val currentId by vm.currentMemberId.collectAsStateWithLifecycle()
    val types = HealthType.entries

    // How many of each type, in the order of HealthType.entries.
    var counts by rememberSaveable { mutableStateOf(IntArray(types.size)) }
    var notes by rememberSaveable { mutableStateOf("") }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var memberId by rememberSaveable { mutableStateOf(currentId) }
    var whenMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    val meds = remember { mutableStateListOf<MedForm>() }
    val medNames by vm.medNames.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val knownMeds = (reminders.filter { it.petId == petId && it.kind == ReminderKind.MEDICATION.name }.map { it.title } + medNames).distinct()

    fun setCount(i: Int, v: Int) {
        counts = counts.copyOf().also { it[i] = v }
    }

    val total = counts.sum()
    val otherIndex = types.indexOf(HealthType.OTHER)
    val validMeds = meds.isNotEmpty() && meds.all { it.isValid }
    val canSave = (total > 0 || validMeds) && meds.all { it.isValid } && (counts[otherIndex] == 0 || notes.isNotBlank())

    Scaffold(topBar = { BackTopBar("Health & meds · ${pet?.name ?: ""}", onBack = onDone) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Labeled("What happened? Tap each one, and use + if it happened more than once.") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.forEachIndexed { i, t ->
                        val selected = counts[i] > 0
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            modifier = Modifier.fillMaxWidth().clickable { setCount(i, if (selected) 0 else 1) },
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${t.emoji}  ${t.label}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Stepper(counts[i], { setCount(i, it) })
                            }
                        }
                    }
                }
            }
            MedsSection(meds, knownMeds, inFood = false, title = "💊 Medication", subtitle = "Pill, injection, liquid, or cream")
            Labeled("When") { DateTimeField(whenMillis) { whenMillis = it } }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(if (counts[otherIndex] > 0) "Describe it" else "Notes (color, amount, where...)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Labeled("Photo") { PhotoField(photoPath, { photoPath = it }) }
            Labeled("Who found it?") { MemberPicker(members, memberId) { memberId = it } }
            Button(
                enabled = canSave,
                onClick = {
                    val time = whenMillis ?: System.currentTimeMillis()
                    var photoUsed = false
                    val events = types.indices.filter { counts[it] > 0 }.map { i ->
                        HealthEvent(
                            petId = petId,
                            type = types[i].name,
                            count = counts[i],
                            notes = notes.trim(),
                            // Attach the photo to one entry, so deleting another entry keeps it.
                            photoPath = if (!photoUsed) photoPath.also { photoUsed = true } else null,
                            memberId = memberId,
                            timestamp = time,
                        )
                    }
                    vm.logHealthEvents(events, meds.map { it.toDose(petId, memberId, time) })
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }
}
