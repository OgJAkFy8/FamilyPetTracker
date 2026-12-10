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

/** The form for one serving (dry or wet) in this meal. */
private class ServingForm(val type: FoodType) {
    var enabled by mutableStateOf(false)
    var foodId by mutableStateOf<String?>(null)
    var name by mutableStateOf("")
    var brand by mutableStateOf("")
    var barcode by mutableStateOf<String?>(null)
    var quarters by mutableIntStateOf(NOT_CHECKED)
    var liked by mutableStateOf(false)
    var photoPath by mutableStateOf<String?>(null)

    val isValid get() = enabled && name.isNotBlank()

    fun select(f: Food) {
        foodId = f.id
        name = f.name
        brand = f.brand
        barcode = f.barcode
    }

    fun toServing() = AppViewModel.Serving(type, foodId, name.trim(), brand.trim(), barcode, quarters, liked, photoPath)

    companion object {
        fun saver(type: FoodType) = listSaver<ServingForm, Any?>(
            save = { listOf(it.enabled, it.foodId, it.name, it.brand, it.barcode, it.quarters, it.liked, it.photoPath) },
            restore = { l ->
                ServingForm(type).apply {
                    enabled = l[0] as Boolean
                    foodId = l[1] as String?
                    name = l[2] as String
                    brand = l[3] as String
                    barcode = l[4] as String?
                    quarters = l[5] as Int
                    liked = l[6] as Boolean
                    photoPath = l[7] as String?
                }
            },
        )
    }
}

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

    val canSave = (dry.enabled || wet.enabled || lastResults.isNotEmpty()) &&
        (!dry.enabled || dry.isValid) && (!wet.enabled || wet.isValid)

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
                    )
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun CollapsibleCard(
    title: String,
    subtitle: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ServingCard(
    form: ServingForm,
    foods: List<Food>,
    snackbar: SnackbarHostState,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val context = LocalContext.current
    CollapsibleCard(
        title = "${form.type.label} food",
        subtitle = if (form.enabled) form.name.ifBlank { "Choose a food" } else "Not serving",
        expanded = form.enabled,
        onToggle = { form.enabled = !form.enabled },
        leading = { Checkbox(checked = form.enabled, onCheckedChange = { form.enabled = it }) },
    ) {
        OutlinedButton(
            onClick = {
                scanBarcode(
                    context,
                    onResult = { code ->
                        scope.launch {
                            val known = foods.firstOrNull { it.barcode == code }
                            if (known != null) {
                                form.select(known)
                                snackbar.showSnackbar("Found ${known.name}")
                            } else {
                                form.foodId = null
                                form.barcode = code
                                form.name = ""
                                form.brand = ""
                                snackbar.showSnackbar("New food. Type its name and it'll be remembered.")
                            }
                        }
                    },
                    onError = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Scan barcode")
        }
        if (foods.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(foods, key = { it.id }) { f ->
                    FilterChip(selected = f.id == form.foodId, onClick = { form.select(f) }, label = { Text(f.name) })
                }
            }
        }
        OutlinedTextField(
            value = form.name,
            onValueChange = {
                form.name = it
                form.foodId = null
            },
            label = { Text("Food name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.brand,
            onValueChange = {
                form.brand = it
                form.foodId = null
            },
            label = { Text("Brand (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        form.barcode?.let { Text("Barcode: $it", style = MaterialTheme.typography.bodySmall) }
        Text("Already eaten? Leave as \"Not yet\" and record it next meal.", style = MaterialTheme.typography.bodySmall)
        AmountAndLike(form.quarters, form.liked, { form.quarters = it }, { form.liked = it }, allowNotYet = true)
        PhotoField(form.photoPath, { form.photoPath = it })
    }
}

/** Quarter chips plus a thumbs-up. */
@Composable
private fun AmountAndLike(
    quarters: Int,
    liked: Boolean,
    onQuarters: (Int) -> Unit,
    onLiked: (Boolean) -> Unit,
    allowNotYet: Boolean = false,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val options = (if (allowNotYet) listOf(NOT_CHECKED) else emptyList()) + (0..4)
            options.forEach { q ->
                FilterChip(
                    selected = quarters == q,
                    onClick = { onQuarters(q) },
                    label = { Text(if (q == NOT_CHECKED) "Not yet" else quartersLabel(q)) },
                )
            }
        }
        IconToggleButton(checked = liked, onCheckedChange = onLiked) {
            Icon(
                if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                contentDescription = "Liked it",
                tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
