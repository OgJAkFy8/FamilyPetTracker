@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.layout.Column
import com.knarrstudio.familypettracker.ui.components.Stepper
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.Member
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.ConfirmDeleteDialog
import com.knarrstudio.familypettracker.ui.components.SectionLabel

@Composable
/** Things set up once in a while: pets, feeding stations, family members, and sharing. */
fun SettingsScreen(
    vm: AppViewModel,
    onAddPet: () -> Unit,
    onEditPet: (String) -> Unit,
    onAddStation: () -> Unit,
    onEditStation: (String) -> Unit,
) {
    val pets by vm.pets.collectAsStateWithLifecycle()
    val stations by vm.stations.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val currentId by vm.currentMemberId.collectAsStateWithLifecycle()
    var newName by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Member?>(null) }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionHeader("Pets", "Add pet", onAddPet) }
            items(pets, key = { "p-" + it.id }) { p ->
                Card(onClick = { onEditPet(p.id) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.knarrstudio.familypettracker.ui.components.PetAvatar(p, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            Text(p.species + if (p.outdoor) " · comes and goes" else "", style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Filled.Edit, contentDescription = "Edit ${p.name}")
                    }
                }
            }
            item { SectionHeader("Dashboard", null, null) }
            item {
                val hours by vm.fedWindowHours.collectAsStateWithLifecycle()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Color a pet's tile when it ate in the last $hours hour${if (hours == 1) "" else "s"}",
                        modifier = Modifier.weight(1f),
                    )
                    Stepper(hours, { vm.setFedWindowHours(it.coerceAtLeast(1)) }, max = 24)
                }
            }
            item { SectionHeader("Feeding stations", "Add station", onAddStation) }
            if (stations.isEmpty()) {
                item {
                    Text(
                        "For a bowl several animals share, like an outdoor feeding spot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(stations, key = { "s-" + it.id }) { st ->
                Card(onClick = { onEditStation(st.id) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🥣  ${st.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.Edit, contentDescription = "Edit ${st.name}")
                    }
                }
            }
            item { SectionHeader("Family", null, null) }
            item {
                Text(
                    "Add everyone who feeds or cares for the pets. Choose who is using this phone, " +
                        "and their name is filled in on every meal and health note. Reminders assigned to " +
                        "someone only ring on their phone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = newName.isNotBlank(),
                        onClick = {
                            vm.addMember(newName.trim())
                            newName = ""
                        },
                    ) { Text("Add") }
                }
            }
            if (members.isNotEmpty()) item { SectionLabel("Who is using this phone?") }
            items(members, key = { it.id }) { m ->
                Card(Modifier.fillMaxWidth().clickable { vm.setCurrentMember(m.id) }) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = m.id == currentId, onClick = { vm.setCurrentMember(m.id) })
                        Text(m.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { toDelete = m }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove ${m.name}")
                        }
                    }
                }
            }
            item { HouseholdCard(vm.sync) }
            item {
                Text(
                    "Later: only the head of household will be able to change these settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    toDelete?.let { m ->
        ConfirmDeleteDialog(
            what = m.name,
            onConfirm = { vm.deleteMember(m) },
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
private fun SectionHeader(title: String, action: String?, onAction: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            androidx.compose.material3.FilledTonalButton(onClick = onAction) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(action)
            }
        }
    }
}
