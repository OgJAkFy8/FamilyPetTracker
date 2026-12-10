@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.data.Food
import com.knarrstudio.familypettracker.ui.AppViewModel
import com.knarrstudio.familypettracker.ui.components.BackTopBar
import com.knarrstudio.familypettracker.ui.components.Labeled
import com.knarrstudio.familypettracker.ui.components.MemberPicker
import com.knarrstudio.familypettracker.ui.components.PhotoField
import com.knarrstudio.familypettracker.util.quartersLabel
import com.knarrstudio.familypettracker.util.scanBarcode
import kotlinx.coroutines.launch

@Composable
fun LogMealScreen(vm: AppViewModel, petId: String, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val pet by remember(petId) { vm.dao.observePet(petId) }.collectAsStateWithLifecycle(initialValue = null)
    val foods by vm.foods.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val currentId by vm.currentMemberId.collectAsStateWithLifecycle()

    var selectedFoodId by rememberSaveable { mutableStateOf<String?>(null) }
    var foodName by rememberSaveable { mutableStateOf("") }
    var brand by rememberSaveable { mutableStateOf("") }
    var barcode by rememberSaveable { mutableStateOf<String?>(null) }
    var quarters by rememberSaveable { mutableIntStateOf(4) }
    var liked by rememberSaveable { mutableStateOf(false) }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var memberId by rememberSaveable { mutableStateOf(currentId) }

    fun selectFood(f: Food) {
        selectedFoodId = f.id
        foodName = f.name
        brand = f.brand
        barcode = f.barcode
    }

    Scaffold(
        topBar = { BackTopBar("Feed ${pet?.name ?: ""}", onBack = onDone) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Labeled("Food") {
                OutlinedButton(
                    onClick = {
                        scanBarcode(
                            context,
                            onResult = { code ->
                                scope.launch {
                                    val known = vm.findFoodByBarcode(code)
                                    if (known != null) {
                                        selectFood(known)
                                        snackbar.showSnackbar("Found ${known.name}")
                                    } else {
                                        selectedFoodId = null
                                        barcode = code
                                        foodName = ""
                                        brand = ""
                                        snackbar.showSnackbar("New food. Type its name below and it'll be remembered.")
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
                            FilterChip(
                                selected = f.id == selectedFoodId,
                                onClick = { selectFood(f) },
                                label = { Text(f.name) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = foodName,
                    onValueChange = {
                        foodName = it
                        if (selectedFoodId != null) selectedFoodId = null
                    },
                    label = { Text("Food name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = brand,
                    onValueChange = {
                        brand = it
                        if (selectedFoodId != null) selectedFoodId = null
                    },
                    label = { Text("Brand (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                barcode?.let {
                    Text("Barcode: $it", style = MaterialTheme.typography.bodySmall)
                }
            }

            Labeled("How much was eaten?") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..4).forEach { q ->
                        FilterChip(
                            selected = quarters == q,
                            onClick = { quarters = q },
                            label = { Text(quartersLabel(q)) },
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledIconToggleButton(
                    checked = liked,
                    onCheckedChange = { liked = it },
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = "Liked it",
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(if (liked) "Liked it!" else "Tap the thumb if they liked it")
            }

            Labeled("Photo") { PhotoField(photoPath, { photoPath = it }) }

            Labeled("Who fed?") { MemberPicker(members, memberId) { memberId = it } }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                enabled = foodName.isNotBlank(),
                onClick = {
                    vm.logMeal(
                        petId = petId,
                        selectedFoodId = selectedFoodId,
                        foodName = foodName.trim(),
                        brand = brand.trim(),
                        barcode = barcode,
                        quarters = quarters,
                        liked = liked,
                        photoPath = photoPath,
                        memberId = memberId,
                        notes = notes.trim(),
                    )
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save meal") }
        }
    }
}
