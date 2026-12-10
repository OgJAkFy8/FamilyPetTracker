@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.knarrstudio.familypettracker.data.Member
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.util.Photos
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        actions = { actions() },
    )
}

@Composable
fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

fun speciesEmoji(species: String): String = when (species.lowercase()) {
    "cat" -> "🐱"
    "dog" -> "🐶"
    "bird" -> "🐦"
    "rabbit" -> "🐰"
    "fish" -> "🐟"
    else -> "🐾"
}

@Composable
fun PetAvatar(pet: Pet, size: Dp = 56.dp) {
    if (pet.photoPath != null) {
        AsyncImage(
            model = File(pet.photoPath),
            contentDescription = pet.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(speciesEmoji(pet.species), style = MaterialTheme.typography.headlineSmall)
        }
    }
}

/** Take a photo with the phone's camera app, and show it once taken. */
@Composable
fun PhotoField(photoPath: String?, onPhotoChange: (String?) -> Unit, label: String = "Add photo") {
    val context = LocalContext.current
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = pendingPath
        if (ok && path != null) {
            photoPath?.let { File(it).delete() }
            onPhotoChange(path)
        } else {
            path?.let { File(it).delete() }
        }
        pendingPath = null
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (photoPath != null) {
            Box {
                AsyncImage(
                    model = File(photoPath),
                    contentDescription = "Photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                IconButton(
                    onClick = {
                        File(photoPath).delete()
                        onPhotoChange(null)
                    },
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        OutlinedButton(onClick = {
            val file = Photos.newPhotoFile(context)
            pendingPath = file.absolutePath
            launcher.launch(Photos.uriFor(context, file))
        }) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (photoPath == null) label else "Retake photo")
        }
    }
}

@Composable
fun MemberPicker(members: List<Member>, selectedId: String?, onSelect: (String?) -> Unit) {
    if (members.isEmpty()) {
        Text(
            "Add your family on the Family tab to record who did this.",
            style = MaterialTheme.typography.bodySmall,
        )
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        members.forEach { m ->
            FilterChip(
                selected = m.id == selectedId,
                onClick = { onSelect(if (m.id == selectedId) null else m.id) },
                label = { Text(m.name) },
            )
        }
    }
}

@Composable
fun ConfirmDeleteDialog(what: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete $what?") },
        text = { Text("This can't be undone.") },
        confirmButton = {
            TextButton(onClick = {
                onConfirm()
                onDismiss()
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EmptyState(emoji: String, title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(emoji, style = MaterialTheme.typography.displaySmall)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun <T> ChipChoice(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

@Composable
fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel(label)
        content()
    }
}

@Composable
fun RowSpacer() = Row { Spacer(Modifier.width(8.dp)) }

/**
 * Shows when something happened, "Now" by default, and lets you change the date and
 * time to record something after the fact.
 */
@Composable
fun DateTimeField(millis: Long?, onChange: (Long?) -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val current = Instant.ofEpochMilli(millis ?: System.currentTimeMillis()).atZone(zone).toLocalDateTime()
    fun pickTime(dateTime: LocalDateTime) {
        TimePickerDialog(
            context,
            { _, h, m -> onChange(dateTime.withHour(h).withMinute(m).withSecond(0).atZone(zone).toInstant().toEpochMilli()) },
            dateTime.hour,
            dateTime.minute,
            DateFormat.is24HourFormat(context),
        ).show()
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            DatePickerDialog(
                context,
                { _, y, mo, d -> pickTime(current.withYear(y).withMonth(mo + 1).withDayOfMonth(d)) },
                current.year,
                current.monthValue - 1,
                current.dayOfMonth,
            ).show()
        }) {
            Icon(Icons.Filled.Schedule, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                if (millis == null) "Now (tap to change)"
                else current.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
            )
        }
        if (millis != null) {
            TextButton(onClick = { onChange(null) }) { Text("Use now") }
        }
    }
}

/** A minus / count / plus control. */
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, max: Int = 20) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { onChange((value - 1).coerceAtLeast(0)) }, enabled = value > 0) { Text("−") }
        Text(
            "$value",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.width(36.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        OutlinedButton(onClick = { onChange((value + 1).coerceAtMost(max)) }) { Text("+") }
    }
}
