@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.HealthType
import com.knarrstudio.familypettracker.data.HealthWithMember
import com.knarrstudio.familypettracker.data.MealWithDetails
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.data.PresenceWithMember
import com.knarrstudio.familypettracker.data.ReminderKind
import com.knarrstudio.familypettracker.reminders.ReminderScheduler
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.EmptyState
import com.knarrstudio.familypettracker.ui.components.PetAvatar
import com.knarrstudio.familypettracker.ui.components.SectionLabel
import com.knarrstudio.familypettracker.util.eatenLabel
import com.knarrstudio.familypettracker.util.formatTime
import com.knarrstudio.familypettracker.util.relativeTime
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private data class Activity(val time: Long, val petName: String, val text: String, val who: String?)

/** The main dashboard: today's reminders, each pet's status, and recent activity. */
@Composable
fun HomeScreen(
    vm: AppViewModel,
    onOpenPet: (String) -> Unit,
    onOpenReminder: (String) -> Unit,
    onOpenStation: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val stations by vm.stations.collectAsStateWithLifecycle()
    val lastFills by vm.lastStationFills.collectAsStateWithLifecycle()
    val pets by vm.pets.collectAsStateWithLifecycle()
    val lastMeals by vm.lastMeals.collectAsStateWithLifecycle()
    val lastPresence by vm.lastPresence.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val currentId by vm.currentMemberId.collectAsStateWithLifecycle()
    val current = members.firstOrNull { it.id == currentId }

    // Refresh times once a minute.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val meals by remember(today) { vm.dao.observeMealsSince(startOfToday) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val health by remember(today) { vm.dao.observeHealthSince(startOfToday) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val presence by remember(today) { vm.dao.observePresenceSince(startOfToday) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val visits by remember(today) { vm.dao.observeStationVisitsSince(startOfToday) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val medsToday by remember(today) { vm.dao.observeMedsSince(startOfToday) }.collectAsStateWithLifecycle(initialValue = emptyList())

    val lastMealByPet = lastMeals.associateBy { it.meal.petId }
    val lastPresenceByPet = lastPresence.associateBy { it.event.petId }
    val petNames = pets.associate { it.id to it.name }
    val todaysReminders = reminders
        .filter { it.active && ReminderScheduler.occursOn(it, today, zone) }
        .sortedBy { java.time.Instant.ofEpochMilli(it.timeMillis).atZone(zone).toLocalTime() }
    val stationNames = stations.associate { it.id to it.name }
    val activity = buildActivity(meals, health, presence, petNames, visits, stationNames, medsToday).take(12)

    val fedWindowHours by vm.fedWindowHours.collectAsStateWithLifecycle()
    val fedSince = now - fedWindowHours * 3600_000L

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Family Pet Tracker") },
                actions = {
                    TextButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Person, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(current?.name ?: "Who are you?")
                    }
                },
            )
        },
    ) { padding ->
        if (pets.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState("🐾", "No pets yet", "Add your cats, dogs, and other animals in Settings.")
                    TextButton(onClick = onOpenSettings) { Text("Open Settings") }
                }
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item { SectionLabel("Pets") }
            items(pets, key = { it.id }) { pet ->
                PetStatusCard(
                    pet = pet,
                    lastMeal = lastMealByPet[pet.id],
                    lastPresence = lastPresenceByPet[pet.id],
                    healthToday = health.filter { it.event.petId == pet.id },
                    now = now,
                    // Fed recently: a meal, or seen eating at a feeding station.
                    recentlyFed = (lastMealByPet[pet.id]?.meal?.timestamp ?: 0L) >= fedSince ||
                        visits.any { it.visit.petId == pet.id && it.visit.timestamp >= fedSince },
                    fedWindowHours = fedWindowHours,
                    onOpen = { onOpenPet(pet.id) },
                )
            }

            if (stations.isNotEmpty()) item { SectionLabel("Feeding stations") }
            items(stations, key = { "s-" + it.id }) { st ->
                val fill = lastFills.filter { it.feeding.stationId == st.id }
                val feedingId = fill.firstOrNull()?.feeding?.feedingId
                val eaters = visits.filter { feedingId != null && it.visit.feedingId == feedingId }
                Card(onClick = { onOpenStation(st.id) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("🥣 ${st.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(stationStatus(fill, now), style = MaterialTheme.typography.bodyMedium)
                        if (eaters.isNotEmpty()) {
                            Text("Ate today: " + eaters.joinToString { visitLabel(it) }, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item { SectionLabel("Today's activity") }
            if (activity.isEmpty()) {
                item { Text("Nothing logged yet today.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(activity) { a ->
                Row {
                    Text(formatTime(a.time), style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(72.dp))
                    Text(
                        "${a.petName}: ${a.text}" + (a.who?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

private fun buildActivity(
    meals: List<MealWithDetails>,
    health: List<HealthWithMember>,
    presence: List<PresenceWithMember>,
    petNames: Map<String, String>,
    visits: List<com.knarrstudio.familypettracker.data.StationVisitWithDetails>,
    stationNames: Map<String, String>,
    meds: List<com.knarrstudio.familypettracker.data.MedDoseWithMember>,
): List<Activity> {
    val list = mutableListOf<Activity>()
    meds.forEach { d -> list += Activity(d.dose.timestamp, petNames[d.dose.petId] ?: "?", medLabel(d), d.memberName) }
    visits.forEach { v ->
        val station = stationNames[v.visit.stationId] ?: "a station"
        val label = visitLabel(v)
        list += Activity(v.visit.timestamp, station, "$label ate", v.memberName)
    }
    meals.groupBy { it.meal.petId to it.meal.timestamp }.forEach { (key, servings) ->
        val foods = servings.joinToString(" + ") { it.foodName ?: "food" }
        list += Activity(key.second, petNames[key.first] ?: "?", "fed $foods", servings.first().memberName)
    }
    health.forEach { h ->
        val t = HealthType.from(h.event.type)
        val n = if (h.event.count > 1) " ×${h.event.count}" else ""
        list += Activity(h.event.timestamp, petNames[h.event.petId] ?: "?", "${t.emoji} ${t.label.lowercase()}$n", h.memberName)
    }
    presence.forEach { p ->
        list += Activity(p.event.timestamp, petNames[p.event.petId] ?: "?", if (p.event.arrived) "🏠 arrived" else "🌳 left", p.memberName)
    }
    return list.sortedByDescending { it.time }
}

@Composable
private fun PetStatusCard(
    pet: Pet,
    lastMeal: MealWithDetails?,
    lastPresence: PresenceWithMember?,
    healthToday: List<HealthWithMember>,
    now: Long,
    recentlyFed: Boolean,
    fedWindowHours: Int,
    onOpen: () -> Unit,
) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (recentlyFed) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            PetAvatar(pet)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(pet.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    if (lastMeal == null) "🍽️ No meals logged yet"
                    else "🍽️ Fed ${relativeTime(lastMeal.meal.timestamp, now)}" +
                        (lastMeal.memberName?.let { " by $it" } ?: "") +
                        if (lastMeal.meal.quartersEaten >= 0) " · ${eatenLabel(lastMeal.meal.quartersEaten)}" else "",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (pet.outdoor) {
                    val e = lastPresence?.event
                    Text(
                        when {
                            e == null -> "No arrivals logged yet"
                            e.arrived -> "🏠 Here since ${relativeTime(e.timestamp, now)}"
                            else -> "🌳 Away since ${relativeTime(e.timestamp, now)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (healthToday.isNotEmpty()) {
                    val counts = healthToday.groupBy { HealthType.from(it.event.type) }.mapValues { e -> e.value.sumOf { it.event.count } }
                    Text(
                        "Today: " + counts.entries.sortedBy { it.key.ordinal }.joinToString("  ") { "${it.key.emoji}×${it.value}" },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
