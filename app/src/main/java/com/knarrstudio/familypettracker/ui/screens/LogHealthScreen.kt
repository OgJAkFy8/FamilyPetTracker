@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.HealthEvent
import com.knarrstudio.familypettracker.data.HealthType
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.BackTopBar
import com.knarrstudio.familypettracker.ui.components.ChipChoice
import com.knarrstudio.familypettracker.ui.components.Labeled
import com.knarrstudio.familypettracker.ui.components.MemberPicker
import com.knarrstudio.familypettracker.ui.components.PhotoField

@Composable
fun LogHealthScreen(vm: AppViewModel, petId: String, onDone: () -> Unit) {
    val pet by remember(petId) { vm.dao.observePet(petId) }.collectAsStateWithLifecycle(initialValue = null)
    val members by vm.members.collectAsStateWithLifecycle()
    val currentId by vm.currentMemberId.collectAsStateWithLifecycle()

    var type by rememberSaveable { mutableStateOf(HealthType.POOP) }
    var notes by rememberSaveable { mutableStateOf("") }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var memberId by rememberSaveable { mutableStateOf(currentId) }

    Scaffold(topBar = { BackTopBar("Health log · ${pet?.name ?: ""}", onBack = onDone) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Labeled("What happened?") {
                ChipChoice(HealthType.entries, type, { "${it.emoji} ${it.label}" }) { type = it }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(if (type == HealthType.OTHER) "Describe it" else "Notes (color, amount, where...)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Labeled("Photo") { PhotoField(photoPath, { photoPath = it }) }
            Labeled("Who found it?") { MemberPicker(members, memberId) { memberId = it } }
            Button(
                enabled = type != HealthType.OTHER || notes.isNotBlank(),
                onClick = {
                    vm.logHealth(
                        HealthEvent(
                            petId = petId,
                            type = type.name,
                            notes = notes.trim(),
                            photoPath = photoPath,
                            memberId = memberId,
                        )
                    )
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }
}
