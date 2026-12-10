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
import androidx.compose.material3.Button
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
}

@Composable
fun PetDetailScreen(
    vm: AppViewModel,
    petId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onFeed: () -> Unit,
    onHealth: () -> Unit,
) {
    val pet by remember(petId) { vm.dao.observePet(petId) }.collectAsStateWithLifecycle(initialValue = null)
    val meals by remember(petId) { vm.dao.observeMealsForPet(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val health by remember(petId) { vm.dao.observeHealthForPet(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val scores by remember(petId) { vm.dao.observeFoodScores(petId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var toDelete by remember { mutableStateOf<TimelineItem?>(null) }

    val timeline = remember(meals, health) {
        (meals.map { TimelineItem.MealItem(it) } + health.map { TimelineItem.HealthItem(it) })
            .sortedByDescending { it.timestamp }
    }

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
                            Text(p.species, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (p.notes.isNotBlank()) Text(p.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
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
                favorites(scores)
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
                }
            },
            onDismiss = { toDelete = null },
        )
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
            title = "${t.emoji} ${t.label}"
            detail = ""
            photo = item.h.event.photoPath
            notes = item.h.event.notes
            who = item.h.memberName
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
                        "usually eats ${quartersLabel(f.avgQuarters.roundToInt())}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
