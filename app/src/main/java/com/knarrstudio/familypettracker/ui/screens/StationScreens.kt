@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.FoodType
import com.knarrstudio.familypettracker.data.NOT_CHECKED
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.data.Station
import com.knarrstudio.familypettracker.data.StationFeedingWithDetails
import com.knarrstudio.familypettracker.data.StationVisit
import com.knarrstudio.familypettracker.data.StationVisitWithDetails
import com.knarrstudio.familypettracker.data.Visitor
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.BackTopBar
import com.knarrstudio.familypettracker.ui.components.ConfirmDeleteDialog
import com.knarrstudio.familypettracker.ui.components.DateTimeField
import com.knarrstudio.familypettracker.ui.components.EmptyState
import com.knarrstudio.familypettracker.ui.components.Labeled
import com.knarrstudio.familypettracker.ui.components.MemberPicker
import com.knarrstudio.familypettracker.ui.components.SectionLabel
import com.knarrstudio.familypettracker.util.formatDateTime
import com.knarrstudio.familypettracker.util.quartersLabel
import com.knarrstudio.familypettracker.util.relativeTime

/** "🐱 Felix 👍" or "🦝 Raccoon". */
fun visitLabel(v: StationVisitWithDetails): String {
    val kind = Visitor.from(v.visit.visitor)
    val who = if (kind == Visitor.PET) "🐾 ${v.petName ?: "A pet"}" else "${kind.emoji} ${kind.label}"
    return who + if (v.visit.liked) " 👍" else ""
}

/** A short status like "Filled 2 hours ago by Maya". */
fun stationStatus(fill: List<StationFeedingWithDetails>, now: Long): String {
    val first = fill.firstOrNull()?.feeding ?: return "Not filled yet"
    val who = fill.first().memberName?.let { " by $it" } ?: ""
    return "Filled ${relativeTime(first.timestamp, now)}$who"
}

// Adding or changing a station

@Composable
fun StationEditScreen(vm: AppViewModel, stationId: String?, onDone: () -> Unit, onDeleted: () -> Unit) {
    val pets by vm.pets.collectAsStateWithLifecycle()
    var loaded by rememberSaveable { mutableStateOf(stationId == null) }
    var existing by remember { mutableStateOf<Station?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var petIds by rememberSaveable { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val selected = petIds.split(',').filter { it.isNotBlank() }.toSet()

    LaunchedEffect(stationId) {
        if (stationId != null) {
            val s = vm.dao.stationById(stationId)
            existing = s
            if (!loaded && s != null) {
                name = s.name
                notes = s.notes
                petIds = s.petIds
            }
            loaded = true
        }
    }

    Scaffold(
        topBar = {
            BackTopBar(if (stationId == null) "New feeding station" else "Edit station", onBack = onDone) {
                if (existing != null) {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete station") }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("A bowl several animals eat from, like an outdoor feeding spot. Fill it now, and record who ate later.")
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name, e.g. Porch bowl") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Labeled("Who usually eats here?") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pets.forEach { p ->
                        FilterChip(
                            selected = p.id in selected,
                            onClick = {
                                val next = if (p.id in selected) selected - p.id else selected + p.id
                                petIds = next.joinToString(",")
                            },
                            label = { Text(p.name) },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = loaded && name.isNotBlank(),
                onClick = {
                    val base = existing ?: Station(name = name.trim())
                    vm.saveStation(base.copy(name = name.trim(), notes = notes.trim(), petIds = petIds))
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }

    val s = existing
    if (confirmDelete && s != null) {
        ConfirmDeleteDialog(
            what = "${s.name} and its history",
            onConfirm = {
                vm.deleteStation(s)
                onDeleted()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

// A station's page

@Composable
fun StationScreen(vm: AppViewModel, stationId: String, onBack: () -> Unit, onEdit: () -> Unit, onFill: () -> Unit) {
    val station by remember(stationId) { vm.dao.observeStation(stationId) }.collectAsStateWithLifecycle(initialValue = null)
    val feedings by remember(stationId) { vm.dao.observeStationFeedings(stationId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val visits by remember(stationId) { vm.dao.observeStationVisits(stationId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val pets by vm.pets.collectAsStateWithLifecycle()
    var showVisit by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Any?>(null) }
    val now = System.currentTimeMillis()

    // Fills, newest first, each with its servings and who ate from it.
    val fills = feedings.groupBy { it.feeding.feedingId }.values.sortedByDescending { it.first().feeding.timestamp }
    val visitsByFill = visits.groupBy { it.visit.feedingId }

    Scaffold(
        topBar = {
            BackTopBar(station?.name ?: "", onBack = onBack) {
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit station") }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text(station?.name ?: "", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    val usual = station?.petIdList.orEmpty().mapNotNull { id -> pets.firstOrNull { it.id == id }?.name }
                    if (usual.isNotEmpty()) Text("Usually: " + usual.joinToString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stationStatus(fills.firstOrNull().orEmpty(), now))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onFill, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Restaurant, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Fill bowl")
                    }
                    Button(onClick = { showVisit = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Visibility, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Who ate?")
                    }
                }
            }
            if (fills.isEmpty()) {
                item { EmptyState("🥣", "Not filled yet", "Tap \"Fill bowl\" when you put food down.", Modifier.fillMaxWidth().padding(16.dp)) }
            }
            visitsByFill[null]?.let { early ->
                item {
                    Text(
                        "Seen before any fill: " + early.joinToString { visitLabel(it) },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            items(fills, key = { it.first().feeding.feedingId }) { fill ->
                FillCard(
                    fill = fill,
                    visits = visitsByFill[fill.first().feeding.feedingId].orEmpty(),
                    isCurrent = fill === fills.first(),
                    onDeleteVisit = { toDelete = it },
                    onDeleteFill = { toDelete = fill },
                )
            }
        }
    }

    val s = station
    if (showVisit && s != null) {
        VisitDialog(
            vm = vm,
            station = s,
            pets = pets,
            onDismiss = { showVisit = false },
        )
    }
    when (val d = toDelete) {
        is StationVisitWithDetails -> ConfirmDeleteDialog("this visit", { vm.deleteStationVisit(d.visit) }, { toDelete = null })
        is List<*> -> ConfirmDeleteDialog(
            "this fill",
            { d.filterIsInstance<StationFeedingWithDetails>().forEach { vm.deleteStationFeeding(it.feeding) } },
            { toDelete = null },
        )
        else -> Unit
    }
}

@Composable
private fun FillCard(
    fill: List<StationFeedingWithDetails>,
    visits: List<StationVisitWithDetails>,
    isCurrent: Boolean,
    onDeleteVisit: (StationVisitWithDetails) -> Unit,
    onDeleteFill: () -> Unit,
) {
    val first = fill.first()
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (isCurrent) "In the bowl now · " else "") + formatDateTime(first.feeding.timestamp),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    first.memberName?.let { Text("Filled by $it", style = MaterialTheme.typography.bodySmall) }
                }
                IconButton(onClick = onDeleteFill) { Icon(Icons.Filled.Delete, contentDescription = "Delete fill") }
            }
            fill.forEach { f ->
                val gone = if (f.feeding.quartersEaten == NOT_CHECKED) "" else " · ${quartersLabel(f.feeding.quartersEaten)} eaten"
                Text("${FoodType.from(f.feeding.foodType).label}: ${f.foodName ?: "Food"}$gone")
            }
            if (first.feeding.notes.isNotBlank()) Text(first.feeding.notes, style = MaterialTheme.typography.bodySmall)
            if (visits.isEmpty()) {
                Text("No one recorded eating yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                SectionLabel("Who ate")
                visits.forEach { v ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            visitLabel(v) + " · " + formatDateTime(v.visit.timestamp) + (v.memberName?.let { " · seen by $it" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onDeleteVisit(v) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete visit", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/** Tap the pets and other animals seen eating, with a 👍 for pets who went for it. */
@Composable
fun VisitDialog(vm: AppViewModel, station: Station, pets: List<Pet>, onDismiss: () -> Unit) {
    val currentMemberId by vm.currentMemberId.collectAsStateWithLifecycle()
    val chosenPets = remember { mutableStateMapOf<String, Boolean>() } // pet id to liked
    val others = remember { mutableStateListOf<Visitor>() }
    var whenMillis by remember { mutableStateOf<Long?>(null) }
    // Usual eaters first.
    val ordered = pets.sortedBy { if (it.id in station.petIdList) 0 else 1 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Who ate at ${station.name}?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ordered.forEach { p ->
                    val chosen = p.id in chosenPets
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = chosen,
                            onClick = { if (chosen) chosenPets.remove(p.id) else chosenPets[p.id] = false },
                            label = { Text(p.name) },
                            modifier = Modifier.weight(1f),
                        )
                        if (chosen) {
                            val liked = chosenPets[p.id] == true
                            IconToggleButton(checked = liked, onCheckedChange = { chosenPets[p.id] = it }) {
                                Icon(if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp, contentDescription = "${p.name} liked it")
                            }
                        }
                    }
                }
                Text("Other visitors", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Visitor.entries.filter { it != Visitor.PET }.forEach { v ->
                        FilterChip(
                            selected = v in others,
                            onClick = { if (v in others) others.remove(v) else others.add(v) },
                            label = { Text("${v.emoji} ${v.label}") },
                        )
                    }
                }
                DateTimeField(whenMillis) { whenMillis = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = chosenPets.isNotEmpty() || others.isNotEmpty(),
                onClick = {
                    val time = whenMillis ?: System.currentTimeMillis()
                    val visits = chosenPets.map { (petId, liked) ->
                        StationVisit(stationId = station.id, feedingId = null, petId = petId, liked = liked, memberId = currentMemberId, timestamp = time)
                    } + others.map { v ->
                        StationVisit(stationId = station.id, feedingId = null, visitor = v.name, memberId = currentMemberId, timestamp = time)
                    }
                    vm.logStationVisits(station.id, visits)
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// Filling a station

@Composable
fun StationFillScreen(vm: AppViewModel, stationId: String, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val station by remember(stationId) { vm.dao.observeStation(stationId) }.collectAsStateWithLifecycle(initialValue = null)
    val foods by vm.foods.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val currentId by vm.currentMemberId.collectAsStateWithLifecycle()

    var whenMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var memberId by rememberSaveable { mutableStateOf(currentId) }
    var notes by rememberSaveable { mutableStateOf("") }
    val dry = rememberSaveable(saver = ServingForm.saver(FoodType.DRY)) { ServingForm(FoodType.DRY) }
    val wet = rememberSaveable(saver = ServingForm.saver(FoodType.WET)) { ServingForm(FoodType.WET) }

    var lastFill by remember { mutableStateOf<List<StationFeedingWithDetails>>(emptyList()) }
    val lastResults = remember { mutableStateMapOf<String, Int>() }
    var lastExpanded by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(stationId, whenMillis) {
        lastFill = vm.dao.lastStationFill(stationId, whenMillis ?: System.currentTimeMillis())
        lastResults.keys.retainAll(lastFill.map { it.feeding.id }.toSet())
        if (!dry.enabled && !wet.enabled) {
            lastFill.forEach { f ->
                val form = if (FoodType.from(f.feeding.foodType) == FoodType.WET) wet else dry
                if (!form.enabled && f.feeding.foodId != null && f.foodName != null) {
                    form.enabled = true
                    form.foodId = f.feeding.foodId
                    form.name = f.foodName
                    form.brand = f.foodBrand.orEmpty()
                }
            }
            if (!dry.enabled && !wet.enabled) dry.enabled = true
        }
    }

    val canSave = (dry.enabled || wet.enabled || lastResults.isNotEmpty()) &&
        (!dry.enabled || dry.isValid) && (!wet.enabled || wet.isValid)

    Scaffold(
        topBar = { BackTopBar("Fill ${station?.name ?: ""}", onBack = onDone) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Labeled("When") { DateTimeField(whenMillis) { whenMillis = it } }
            if (lastFill.isNotEmpty()) {
                CollapsibleCard(
                    title = "Last fill",
                    subtitle = "Put down ${formatDateTime(lastFill.first().feeding.timestamp)}",
                    expanded = lastExpanded,
                    onToggle = { lastExpanded = !lastExpanded },
                ) {
                    Text("How much is gone?", style = MaterialTheme.typography.bodyMedium)
                    lastFill.forEach { f ->
                        val q = lastResults[f.feeding.id] ?: f.feeding.quartersEaten
                        Text("${FoodType.from(f.feeding.foodType).label} · ${f.foodName ?: "Food"}", fontWeight = FontWeight.SemiBold)
                        AmountAndLike(q, false, { lastResults[f.feeding.id] = it }, {}, showLike = false)
                    }
                }
            }
            SectionTitle("Put in the bowl now")
            ServingCard(dry, foods, snackbar, scope, showLike = false)
            ServingCard(wet, foods, snackbar, scope, showLike = false)
            Labeled("Who filled it?") { MemberPicker(members, memberId) { memberId = it } }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = canSave,
                onClick = {
                    vm.fillStation(
                        stationId = stationId,
                        lastFillResults = lastResults.toMap(),
                        servings = listOf(dry, wet).filter { it.isValid }.map { it.toServing() },
                        memberId = memberId,
                        notes = notes.trim(),
                        timestamp = whenMillis ?: System.currentTimeMillis(),
                    )
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }
}
