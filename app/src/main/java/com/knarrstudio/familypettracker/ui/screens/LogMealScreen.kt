@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import com.knarrstudio.familypettracker.data.ReminderKind
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.Food
import com.knarrstudio.familypettracker.data.FoodType
import com.knarrstudio.familypettracker.data.MealWithDetails
import com.knarrstudio.familypettracker.data.NOT_CHECKED
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.BackTopBar
import com.knarrstudio.familypettracker.ui.components.DateTimeField
import com.knarrstudio.familypettracker.ui.components.Labeled
import com.knarrstudio.familypettracker.ui.components.MemberPicker
import com.knarrstudio.familypettracker.ui.components.PhotoField
import com.knarrstudio.familypettracker.util.formatDateTime
import com.knarrstudio.familypettracker.util.quartersLabel
import com.knarrstudio.familypettracker.util.scanBarcode
import kotlinx.coroutines.launch

@Composable
fun LogMealScreen(vm: AppViewModel, petId: String, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val pet by remember(petId) { vm.dao.observePet(petId) }.collectAsStateWithLifecycle(initialValue = null)
    val foods by vm.foods.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val currentId by vm.currentMemberId.collectAsStateWithLifecycle()

    var whenMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var memberId by rememberSaveable { mutableStateOf(currentId) }
    var notes by rememberSaveable { mutableStateOf("") }
    val dry = rememberSaveable(saver = ServingForm.saver(FoodType.DRY)) { ServingForm(FoodType.DRY) }
    val wet = rememberSaveable(saver = ServingForm.saver(FoodType.WET)) { ServingForm(FoodType.WET) }
    val meds = remember { mutableStateListOf<MedForm>() }
    val medNames by vm.medNames.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val knownMeds = (reminders.filter { it.petId == petId && it.kind == ReminderKind.MEDICATION.name }.map { it.title } + medNames).distinct()

    // The previous feeding, so you can record how much of it got eaten.
    var lastFeeding by remember { mutableStateOf<List<MealWithDetails>>(emptyList()) }
    val lastResults = remember { mutableStateMapOf<String, Pair<Int, Boolean>>() }
    var lastExpanded by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(petId, whenMillis) {
        val before = whenMillis ?: System.currentTimeMillis()
        lastFeeding = vm.dao.lastFeeding(petId, before)
        lastResults.keys.retainAll(lastFeeding.map { it.meal.id }.toSet())
        // Start with a serving open for each kind served last time, prefilled with the same food.
        if (!dry.enabled && !wet.enabled) {
            lastFeeding.forEach { m ->
                val form = when (FoodType.from(m.meal.foodType)) {
                    FoodType.WET -> wet
                    else -> dry
                }
                if (!form.enabled && m.meal.foodId != null && m.foodName != null) {
                    form.enabled = true
                    form.foodId = m.meal.foodId
                    form.name = m.foodName
                    form.brand = m.foodBrand.orEmpty()
                }
            }
            if (!dry.enabled && !wet.enabled) dry.enabled = true
        }
    }

    val canSave = (dry.enabled || wet.enabled || lastResults.isNotEmpty() || meds.isNotEmpty()) &&
        (!dry.enabled || dry.isValid) && (!wet.enabled || wet.isValid) && meds.all { it.isValid }

    Scaffold(
        topBar = { BackTopBar("Feed ${pet?.name ?: ""}", onBack = onDone) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Labeled("When") { DateTimeField(whenMillis) { whenMillis = it } }

            if (lastFeeding.isNotEmpty()) {
                CollapsibleCard(
                    title = "Last meal",
                    subtitle = "Served ${formatDateTime(lastFeeding.first().meal.timestamp)}" +
                        (lastFeeding.first().memberName?.let { " by $it" } ?: ""),
                    expanded = lastExpanded,
                    onToggle = { lastExpanded = !lastExpanded },
                ) {
                    Text("How much of it was eaten?", style = MaterialTheme.typography.bodyMedium)
                    lastFeeding.forEach { m ->
                        val result = lastResults[m.meal.id] ?: (m.meal.quartersEaten to m.meal.liked)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${FoodType.from(m.meal.foodType).label} · ${m.foodName ?: "Food"}",
                                fontWeight = FontWeight.SemiBold,
                            )
                            AmountAndLike(
                                quarters = result.first,
                                liked = result.second,
                                onQuarters = { lastResults[m.meal.id] = it to result.second },
                                onLiked = { lastResults[m.meal.id] = result.first to it },
                            )
                        }
                    }
                }
            }

            SectionTitle("This meal")
            ServingCard(dry, foods, snackbar, scope)
            ServingCard(wet, foods, snackbar, scope)
            MedsSection(meds, knownMeds, inFood = true, title = "💊 Meds in this meal", subtitle = "A pill or medicine mixed into the food")

            Labeled("Who fed?") { MemberPicker(members, memberId) { memberId = it } }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                enabled = canSave,
                onClick = {
                    vm.logFeeding(
                        petId = petId,
                        lastMealResults = lastResults.toMap(),
                        servings = listOf(dry, wet).filter { it.isValid }.map { it.toServing() },
                        memberId = memberId,
                        notes = notes.trim(),
                        timestamp = whenMillis ?: System.currentTimeMillis(),
                        meds = meds.map { it.toDose(petId, memberId, 0L) },
                    )
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }
}

