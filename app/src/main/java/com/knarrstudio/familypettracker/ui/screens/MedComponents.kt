@file:OptIn(ExperimentalLayoutApi::class)

package com.knarrstudio.familypettracker.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.knarrstudio.familypettracker.data.MedDose
import com.knarrstudio.familypettracker.data.MedDoseWithMember
import com.knarrstudio.familypettracker.data.MedMethod
import com.knarrstudio.familypettracker.data.MedOutcome

/** One medicine being recorded. */
internal class MedForm(val inFood: Boolean) {
    var name by mutableStateOf("")
    var dose by mutableStateOf("")
    var method by mutableStateOf(if (inFood) MedMethod.IN_FOOD else MedMethod.PILL)
    var outcome by mutableStateOf(MedOutcome.GIVEN)

    val isValid get() = name.isNotBlank()

    fun toDose(petId: String, memberId: String?, timestamp: Long) = MedDose(
        petId = petId,
        name = name.trim(),
        dose = dose.trim(),
        method = method.name,
        outcome = outcome.name,
        memberId = memberId,
        timestamp = timestamp,
    )
}

/** "💊 Amoxicillin 50 mg · Pill · Refused". */
internal fun medLabel(d: MedDose): String {
    val method = MedMethod.from(d.method)
    val parts = mutableListOf(method.label)
    val outcome = MedOutcome.from(d.outcome)
    if (method != MedMethod.IN_FOOD || outcome != MedOutcome.GIVEN) parts += outcome.label
    return "${method.emoji} ${d.name}${if (d.dose.isNotBlank()) " " + d.dose else ""} · " + parts.joinToString(" · ")
}

internal fun medLabel(d: MedDoseWithMember) = medLabel(d.dose)

/** A section to add one or more medicines, picked from ones given before or typed in. */
@Composable
internal fun MedsSection(
    forms: SnapshotStateList<MedForm>,
    knownNames: List<String>,
    inFood: Boolean,
    title: String,
    subtitle: String,
) {
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    CollapsibleCard(
        title = title,
        subtitle = if (forms.isEmpty()) subtitle else forms.filter { it.isValid }.joinToString { it.name }.ifBlank { subtitle },
        expanded = expanded || forms.isNotEmpty(),
        onToggle = {
            if (forms.isEmpty()) {
                expanded = !expanded
                if (expanded) forms.add(MedForm(inFood))
            } else {
                expanded = !expanded
            }
        },
    ) {
        forms.forEachIndexed { i, form ->
            MedFormCard(form, knownNames, onRemove = { forms.removeAt(i) })
        }
        OutlinedButton(onClick = { forms.add(MedForm(inFood)) }) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (forms.isEmpty()) "Add a medicine" else "Add another medicine")
        }
    }
}

@Composable
private fun MedFormCard(form: MedForm, knownNames: List<String>, onRemove: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { form.name = it },
                    label = { Text("Medicine") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = "Remove medicine") }
            }
            val suggestions = knownNames.filter { it != form.name }
            if (suggestions.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(suggestions) { n -> AssistChip(onClick = { form.name = n }, label = { Text(n) }) }
                }
            }
            OutlinedTextField(
                value = form.dose,
                onValueChange = { form.dose = it },
                label = { Text("Dose (optional), e.g. ½ pill or 0.5 ml") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!form.inFood) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MedMethod.entries.filter { it != MedMethod.IN_FOOD }.forEach { m ->
                        FilterChip(selected = form.method == m, onClick = { form.method = m }, label = { Text("${m.emoji} ${m.label}") })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MedOutcome.entries.forEach { o ->
                        FilterChip(selected = form.outcome == o, onClick = { form.outcome = o }, label = { Text(o.label) })
                    }
                }
            } else {
                Text(
                    "Recorded as mixed into this meal. How much of the meal gets eaten shows whether it went down.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
