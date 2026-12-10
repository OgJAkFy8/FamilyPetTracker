@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.BackTopBar
import com.knarrstudio.familypettracker.ui.components.ChipChoice
import com.knarrstudio.familypettracker.ui.components.ConfirmDeleteDialog
import com.knarrstudio.familypettracker.ui.components.Labeled
import com.knarrstudio.familypettracker.ui.components.PhotoField

private val speciesOptions = listOf("Cat", "Dog", "Bird", "Rabbit", "Fish", "Other")

@Composable
fun PetEditScreen(vm: AppViewModel, petId: String?, onDone: () -> Unit, onDeleted: () -> Unit) {
    var loaded by rememberSaveable { mutableStateOf(petId == null) }
    var existing by remember { mutableStateOf<Pet?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var species by rememberSaveable { mutableStateOf("Cat") }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var outdoor by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(petId) {
        if (petId != null) {
            val pet = vm.dao.petById(petId)
            existing = pet
            if (!loaded && pet != null) {
                name = pet.name
                species = pet.species
                photoPath = pet.photoPath
                notes = pet.notes
                outdoor = pet.outdoor
            }
            loaded = true
        }
    }

    Scaffold(
        topBar = {
            BackTopBar(if (petId == null) "Add pet" else "Edit pet", onBack = onDone) {
                if (existing != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete pet")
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Labeled("Kind of animal") {
                ChipChoice(speciesOptions, species, { it }) { species = it }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Comes and goes", style = MaterialTheme.typography.titleMedium)
                    Text("For outdoor or feral pets: track arrivals and departures", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = outdoor, onCheckedChange = { outdoor = it })
            }
            Labeled("Photo") {
                PhotoField(photoPath, { photoPath = it }, label = "Take a photo")
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (allergies, vet, diet...)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = name.isNotBlank() && loaded,
                onClick = {
                    val base = existing ?: Pet(name = name.trim(), species = species)
                    vm.savePet(base.copy(name = name.trim(), species = species, photoPath = photoPath, notes = notes.trim(), outdoor = outdoor))
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }

    val pet = existing
    if (confirmDelete && pet != null) {
        ConfirmDeleteDialog(
            what = "${pet.name} and all of ${pet.name}'s records",
            onConfirm = {
                vm.deletePet(pet)
                onDeleted()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
