@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.NotificationAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.knarrstudio.familypettracker.data.FoodScore
import com.knarrstudio.familypettracker.data.HealthType
import com.knarrstudio.familypettracker.data.HealthWithMember
import com.knarrstudio.familypettracker.data.MealWithDetails
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.data.MedDoseWithMember
import com.knarrstudio.familypettracker.data.PetStationMeal
import com.knarrstudio.familypettracker.data.Station
import com.knarrstudio.familypettracker.data.StationVisit
import com.knarrstudio.familypettracker.data.NOT_CHECKED
import com.knarrstudio.familypettracker.data.PresenceEvent
import com.knarrstudio.familypettracker.data.PresenceWithMember
import com.knarrstudio.familypettracker.data.ReminderKind
import com.knarrstudio.familypettracker.reminders.ReminderScheduler
import com.knarrstudio.familypettracker.ui.components.DateTimeField
import com.knarrstudio.familypettracker.util.formatTime
import com.knarrstudio.familypettracker.util.relativeTime
import java.time.LocalDate
import java.time.ZoneId
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.BackTopBar
import com.knarrstudio.familypettracker.ui.components.ConfirmDeleteDialog
import com.knarrstudio.familypettracker.ui.components.EmptyState
import com.knarrstudio.familypettracker.ui.components.PetAvatar
import com.knarrstudio.familypettracker.ui.components.SectionLabel
import com.knarrstudio.familypettracker.util.eatenLabel
import com.knarrstudio.familypettracker.util.formatDateTime
import com.knarrstudio.familypettracker.util.quartersLabel
import java.io.File
import kotlin.math.roundToInt

private sealed interface TimelineItem {
    val timestamp: Long
    val key: String

    data class MealItem(val m: MealWithDetails) : TimelineItem {
        override val timestamp get() = m.meal.timestamp
        override val key get() = "m-" + m.meal.id
    }

    data class HealthItem(val h: HealthWithMember) : TimelineItem {
        override val timestamp get() = h.event.timestamp
        override val key get() = "h-" + h.event.id
    }

    /** Eating at a feeding station: one visit, with the foods that were in the bowl. */
    data class StationItem(val rows: List<PetStationMeal>) : TimelineItem {
        override val timestamp get() = rows.first().timestamp
        override val key get() = "s-" + rows.first().visitId
    }

    data class MedItem(val d: MedDoseWithMember) : TimelineItem {
        override val timestamp get() = d.dose.timestamp
        override val key get() = "d-" + d.dose.id
    }

    data class PresenceItem(val p: PresenceWithMember) : TimelineItem {
        override val timestamp get() = p.event.timestamp
        override val key get() = "p-" + p.event.id
    }
}

@Composable
fun PetDetailScreen(
    vm: AppViewModel,
    petId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onFeed: () -> Unit,
    onHealth: () -> Unit,
    onAddReminder: () -> Unit,
    onOpenReminder: (String) -> Unit,
) {
    val pet by remember(petId) { vm.dao.observePet(petId) }.collectAsStateWithLifecycle(initialValue = null)
    val meals by remember(petId) { vm.dao.observeMealsForPet(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val health by remember(petId) { vm.dao.observeHealthForPet(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val scores by remember(petId) { vm.dao.observeFoodScores(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val presence by remember(petId) { vm.dao.observePresenceForPet(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val stationMeals by remember(petId) { vm.dao.observePetStationMeals(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val stations by vm.stations.collectAsStateWithLifecycle()
    val meds by remember(petId) { vm.dao.observeMedsForPet(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val lastFills by vm.lastStationFills.collectAsStateWithLifecycle()
    var askStation by remember { mutableStateOf<Pair<Station, Long>?>(null) }
    val currentMemberId by vm.currentMemberId.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var toDelete by remember { mutableStateOf<TimelineItem?>(null) }
    var presenceDialog by remember { mutableStateOf<Boolean?>(null) } // true = arrived

    val timeline = remember(meals, health, presence, stationMeals, meds) {
        (meals.map { TimelineItem.MealItem(it) } +
            meds.map { TimelineItem.MedItem(it) } +
            stationMeals.groupBy { it.visitId }.values.map { TimelineItem.StationItem(it) } +
            health.map { TimelineItem.HealthItem(it) } +
            presence.map { TimelineItem.PresenceItem(it) })
            .sortedByDescending { it.timestamp }
    }
    val zone = ZoneId.systemDefault()
    val startOfToday = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
    val now = System.currentTimeMillis()
    val upcoming = reminders
        .filter { it.petId == petId }
        .mapNotNull { r -> ReminderScheduler.nextTrigger(r, now)?.let { r to it } }
        .filter { it.second < now + 7 * 24 * 3600_000L }
        .sortedBy { it.second }

    Scaffold(
        topBar = {
            BackTopBar(pet?.name ?: "", onBack = onBack) {
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit pet") }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                pet?.let { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PetAvatar(p, size = 72.dp)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(p.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                            Text(p.species + if (p.outdoor) " · comes and goes" else "", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (p.outdoor) {
                                val last = presence.firstOrNull()?.event
                                Text(
                                    when {
                                        last == null -> "No arrivals logged yet"
                                        last.arrived -> "🏠 Here since ${relativeTime(last.timestamp, now)}"
                                        else -> "🌳 Away since ${relativeTime(last.timestamp, now)}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onFeed, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Restaurant, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Feed")
                        }
                        Button(onClick = onHealth, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.MedicalServices, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Health & meds")
                        }
                    }
                    if (pet?.outdoor == true) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { presenceDialog = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Arrived")
                            }
                            FilledTonalButton(onClick = { presenceDialog = false }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Left")
                            }
                        }
                    }
                    OutlinedButton(onClick = onAddReminder, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.NotificationAdd, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add med or appointment reminder")
                    }
                }
            }
            item {
                TodayCard(
                    meals.filter { it.meal.timestamp >= startOfToday },
                    health.filter { it.event.timestamp >= startOfToday },
                    meds.filter { it.dose.timestamp >= startOfToday },
                    now,
                )
            }
            if (upcoming.isNotEmpty()) {
                item { SectionLabel("Coming up") }
                items(upcoming, key = { "r-" + it.first.id }) { (r, at) ->
                    Card(onClick = { onOpenReminder(r.id) }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(ReminderKind.from(r.kind).emoji, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(r.title, style = MaterialTheme.typography.titleSmall)
                                Text(formatDateTime(at), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            item {
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("History") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Favorite foods") })
                }
            }
            if (tab == 0) {
                if (timeline.isEmpty()) {
                    item { EmptyState("📋", "Nothing logged yet", "Meals and health notes will show up here.", Modifier.fillMaxWidth().padding(24.dp)) }
                }
                items(timeline, key = { it.key }) { item ->
                    TimelineRow(item, onDelete = { toDelete = item })
                }
            } else {
                favorites(combineScores(scores, stationMeals))
            }
        }
    }

    toDelete?.let { item ->
        ConfirmDeleteDialog(
            what = "this entry",
            onConfirm = {
                when (item) {
                    is TimelineItem.MealItem -> vm.deleteMeal(item.m.meal)
                    is TimelineItem.HealthItem -> vm.deleteHealth(item.h.event)
                    is TimelineItem.PresenceItem -> vm.deletePresence(item.p.event)
                    is TimelineItem.MedItem -> vm.deleteMedDose(item.d.dose)
                    is TimelineItem.StationItem -> {
                        val r = item.rows.first()
                        vm.deleteStationVisit(StationVisit(id = r.visitId, stationId = "", feedingId = r.feedingId))
                    }
                }
            },
            onDismiss = { toDelete = null },
        )
    }

    val p = pet
    val arrived = presenceDialog
    if (p != null && arrived != null) {
        PresenceDialog(
            pet = p,
            arrived = arrived,
            onSave = { time, notes ->
                vm.logPresence(PresenceEvent(petId = p.id, arrived = arrived, notes = notes, memberId = currentMemberId, timestamp = time))
                if (arrived) {
                    // If a station this pet uses has food down, ask whether they ate there.
                    val open = stations.firstOrNull { st ->
                        p.id in st.petIdList && lastFills.any { it.feeding.stationId == st.id && it.feeding.quartersEaten == NOT_CHECKED }
                    }
                    if (open != null) askStation = open to time
                }
            },
            onDismiss = { presenceDialog = null },
        )
    }

    val ask = askStation
    if (p != null && ask != null) {
        AteAtStationDialog(
            pet = p,
            station = ask.first,
            onAnswer = { _, liked ->
                vm.logStationVisits(
                    ask.first.id,
                    listOf(StationVisit(stationId = ask.first.id, feedingId = null, petId = p.id, liked = liked, memberId = currentMemberId, timestamp = ask.second)),
                )
            },
            onDismiss = { askStation = null },
        )
    }
}

@Composable
private fun AteAtStationDialog(pet: Pet, station: Station, onAnswer: (ate: Boolean, liked: Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Did ${pet.name} eat at ${station.name}?") },
        text = { Text("The bowl has food down. Record it now, or later from the station.") },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { onAnswer(true, true); onDismiss() }) { Text("Yes, and liked it 👍") }
                TextButton(onClick = { onAnswer(true, false); onDismiss() }) { Text("Yes") }
                TextButton(onClick = onDismiss) { Text("No / not sure") }
            }
        },
    )
}

/** Adds what a pet ate at stations to its favorite foods. A shared fill counts toward likes but not the amount. */
private fun combineScores(scores: List<FoodScore>, stationMeals: List<PetStationMeal>): List<FoodScore> {
    data class Acc(var name: String, var brand: String, var barcode: String?, var served: Int, var liked: Int, var qSum: Double, var qCount: Int)
    val acc = linkedMapOf<String, Acc>()
    scores.forEach { s ->
        val checked = s.avgQuarters != null
        // Approximate the checked count by the served count for meals logged directly.
        acc[s.foodId] = Acc(s.name, s.brand, s.barcode, s.timesServed, s.timesLiked, (s.avgQuarters ?: 0.0) * s.timesServed, if (checked) s.timesServed else 0)
    }
    stationMeals.filter { it.foodId != null && it.foodName != null }.forEach { m ->
        val a = acc.getOrPut(m.foodId!!) { Acc(m.foodName!!, m.foodBrand.orEmpty(), m.barcode, 0, 0, 0.0, 0) }
        a.served += 1
        if (m.liked) a.liked += 1
        val q = m.quartersEaten
        if (m.petsSharing <= 1 && q != null && q >= 0) {
            a.qSum += q
            a.qCount += 1
        }
    }
    return acc.map { (id, a) ->
        FoodScore(id, a.name, a.brand, a.barcode, a.served, a.liked, if (a.qCount == 0) null else a.qSum / a.qCount)
    }
}

@Composable
private fun PresenceDialog(pet: Pet, arrived: Boolean, onSave: (Long, String) -> Unit, onDismiss: () -> Unit) {
    var whenMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (arrived) "${pet.name} arrived" else "${pet.name} left") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DateTimeField(whenMillis) { whenMillis = it }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(whenMillis ?: System.currentTimeMillis(), notes.trim())
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TodayCard(meals: List<MealWithDetails>, health: List<HealthWithMember>, meds: List<MedDoseWithMember>, now: Long) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Today")
            val feedings = meals.map { it.meal.timestamp }.distinct().size
            val last = meals.maxByOrNull { it.meal.timestamp }
            Text(
                if (last == null) "🍽️ Not fed yet today"
                else "🍽️ Fed $feedings time${if (feedings == 1) "" else "s"} · last ${relativeTime(last.meal.timestamp, now)}" +
                    (last.memberName?.let { " by $it" } ?: ""),
            )
            val counts = health.groupBy { HealthType.from(it.event.type) }.mapValues { e -> e.value.sumOf { it.event.count } }
            Text(
                if (counts.isEmpty()) "No health notes today"
                else counts.entries.sortedBy { it.key.ordinal }.joinToString("   ") { "${it.key.emoji} ${it.key.label} ×${it.value}" },
            )
            meds.sortedBy { it.dose.timestamp }.forEach { d ->
                Text(medLabel(d) + " · " + formatTime(d.dose.timestamp) + (d.memberName?.let { " by $it" } ?: ""))
            }
        }
    }
}

@Composable
private fun TimelineRow(item: TimelineItem, onDelete: () -> Unit) {
    val title: String
    val detail: String
    val photo: String?
    val notes: String
    val who: String?
    when (item) {
        is TimelineItem.MealItem -> {
            val m = item.m
            val food = listOfNotNull(m.foodName, m.foodBrand?.takeIf { it.isNotBlank() }).joinToString(" · ")
            title = "🍽️ " + food.ifBlank { "Meal" } + (if (m.meal.liked) "  👍" else "")
            detail = eatenLabel(m.meal.quartersEaten).replaceFirstChar { it.uppercase() }
            photo = m.meal.photoPath
            notes = m.meal.notes
            who = m.memberName
        }
        is TimelineItem.HealthItem -> {
            val t = HealthType.from(item.h.event.type)
            title = "${t.emoji} ${t.label}" + if (item.h.event.count > 1) " ×${item.h.event.count}" else ""
            detail = ""
            photo = item.h.event.photoPath
            notes = item.h.event.notes
            who = item.h.memberName
        }
        is TimelineItem.MedItem -> {
            title = medLabel(item.d)
            detail = ""
            photo = null
            notes = item.d.dose.notes
            who = item.d.memberName
        }
        is TimelineItem.StationItem -> {
            val r = item.rows.first()
            val foods = item.rows.mapNotNull { it.foodName }.distinct().joinToString(" + ")
            title = "🥣 Ate at ${r.stationName}" + (if (r.liked) "  👍" else "")
            detail = listOfNotNull(
                foods.ifBlank { null },
                if (r.petsSharing > 1) "shared with ${r.petsSharing - 1} other${if (r.petsSharing > 2) "s" else ""}" else null,
            ).joinToString(" · ")
            photo = null
            notes = ""
            who = null
        }
        is TimelineItem.PresenceItem -> {
            title = if (item.p.event.arrived) "🏠 Arrived" else "🌳 Left"
            detail = ""
            photo = null
            notes = item.p.event.notes
            who = item.p.memberName
        }
    }
    val by = who?.let { " · by $it" } ?: ""
    val subtitle = listOf(detail, formatDateTime(item.timestamp) + by).filter { it.isNotBlank() }.joinToString(" · ")

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            if (photo != null) {
                AsyncImage(
                    model = File(photo),
                    contentDescription = "Photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (notes.isNotBlank()) Text(notes, style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.favorites(scores: List<FoodScore>) {
    val ranked = scores.sortedWith(compareByDescending<FoodScore> { it.score }.thenByDescending { it.timesServed })
    if (ranked.isEmpty()) {
        item {
            EmptyState(
                "⭐",
                "No favorites yet",
                "Log meals with a food name (scanning the barcode is easiest) and tap 👍 when they like it.",
                Modifier.fillMaxWidth().padding(24.dp),
            )
        }
        return
    }
    val plan = ranked.filter { it.timesServed >= 2 && it.score >= 0.6 }.take(3)
    item {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Suggested eating plan")
                if (plan.isEmpty()) {
                    Text("Keep logging. After a food has been served at least twice, the best ones show up here.")
                } else {
                    Text("Rotate between these foods, which get the most thumbs-ups and get eaten the most:")
                    plan.forEachIndexed { i, f -> Text("${i + 1}. ${f.name}${if (f.brand.isNotBlank()) " (${f.brand})" else ""}", fontWeight = FontWeight.SemiBold) }
                }
                val avoid = ranked.filter { it.timesServed >= 2 && it.score < 0.3 }
                if (avoid.isNotEmpty()) {
                    Text("Usually left uneaten: " + avoid.joinToString { it.name }, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    item { SectionLabel("All foods, best first") }
    items(ranked, key = { it.foodId }) { f ->
        Card {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    f.name + if (f.brand.isNotBlank()) " · ${f.brand}" else "",
                    style = MaterialTheme.typography.titleSmall,
                )
                LinearProgressIndicator(progress = { f.score.toFloat() }, modifier = Modifier.fillMaxWidth())
                Text(
                    "👍 ${f.timesLiked} of ${f.timesServed} meals (${(f.likedRatio * 100).roundToInt()}%) · " +
                        (f.avgQuarters?.let { "usually eats ${quartersLabel(it.roundToInt())}" } ?: "bowl not checked yet"),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
