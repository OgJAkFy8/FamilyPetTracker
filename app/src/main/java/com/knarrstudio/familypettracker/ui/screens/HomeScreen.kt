@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.MealWithDetails
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.EmptyState
import com.knarrstudio.familypettracker.ui.components.PetAvatar
import com.knarrstudio.familypettracker.util.eatenLabel
import com.knarrstudio.familypettracker.util.relativeTime
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onAddPet: () -> Unit,
    onOpenPet: (String) -> Unit,
    onFeed: (String) -> Unit,
    onHealth: (String) -> Unit,
    onChooseMember: () -> Unit,
) {
    val pets by vm.pets.collectAsStateWithLifecycle()
    val lastMeals by vm.lastMeals.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val currentId by vm.currentMemberId.collectAsStateWithLifecycle()
    val current = members.firstOrNull { it.id == currentId }
    val lastByPet = lastMeals.associateBy { it.meal.petId }
    // Refresh "20 minutes ago" once a minute.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Family Pet Tracker") },
                actions = {
                    TextButton(onClick = onChooseMember) {
                        Icon(Icons.Filled.Person, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(current?.name ?: "Who are you?")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddPet,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add pet") },
            )
        },
    ) { padding ->
        if (pets.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                EmptyState("🐾", "No pets yet", "Tap \"Add pet\" to add your first cat, dog, or other animal.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(pets, key = { it.id }) { pet ->
                    PetCard(
                        pet = pet,
                        lastMeal = lastByPet[pet.id],
                        now = now,
                        onOpen = { onOpenPet(pet.id) },
                        onFeed = { onFeed(pet.id) },
                        onHealth = { onHealth(pet.id) },
                    )
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun PetCard(
    pet: Pet,
    lastMeal: MealWithDetails?,
    now: Long,
    onOpen: () -> Unit,
    onFeed: () -> Unit,
    onHealth: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PetAvatar(pet)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(pet.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (lastMeal == null) {
                            "No meals logged yet"
                        } else {
                            val who = lastMeal.memberName?.let { " by $it" } ?: ""
                            "Fed ${relativeTime(lastMeal.meal.timestamp, now)}$who · ${eatenLabel(lastMeal.meal.quartersEaten)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onFeed, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Restaurant, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Feed")
                }
                OutlinedButton(onClick = onHealth, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.MedicalServices, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Health log")
                }
            }
        }
    }
}
