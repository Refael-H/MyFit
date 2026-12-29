package com.myfit.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.myfit.app.data.SetLog
import com.myfit.app.domain.Exercise
import com.myfit.app.domain.Exercises
import com.myfit.app.ui.fmtKg
import com.myfit.app.ui.parseNum

/** "60 kg × 8", "BW × 12" or "BW × 45s". */
fun setText(set: SetLog, ex: Exercise?): String {
    val w = if (set.weightKg == 0f) "BW" else "${fmtKg(set.weightKg)} kg"
    return "$w × ${set.reps}" + if (ex?.timed == true) "s" else ""
}

/**
 * Corrects or deletes one logged set. [others] are the exercise's other sets in the same workout:
 * a misread machine is usually wrong on all of them, so the weight can be fixed in one go.
 */
@Composable
fun EditSetDialog(
    set: SetLog, ex: Exercise, others: List<SetLog>,
    onSave: (List<SetLog>) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit,
) {
    var weight by remember(set.id) { mutableStateOf(fmtKg(set.weightKg)) }
    var reps by remember(set.id) { mutableStateOf(set.reps.toString()) }
    var all by remember(set.id) { mutableStateOf(false) }
    val w = parseNum(weight)?.takeIf { it >= 0f }
    val r = reps.toIntOrNull()?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${ex.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Stepper(
                    weight, { weight = it }, if (ex.isBodyweight) "extra kg" else "kg",
                    step = if (ex.increment > 0f) ex.increment else 1f, decimals = true,
                )
                Stepper(
                    reps, { reps = it }, if (ex.timed) "seconds" else "reps",
                    step = if (ex.timed) 5f else 1f, decimals = false, min = 1f,
                )
                if (others.isNotEmpty()) Row(Modifier.fillMaxWidth().clickable { all = !all }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = all, onCheckedChange = { all = it })
                    Text("Use this weight for all ${others.size + 1} sets")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val fixed = set.copy(weightKg = w!!, reps = r!!)
                    onSave(listOf(fixed) + if (all) others.map { it.copy(weightKg = w) } else emptyList())
                },
                enabled = w != null && r != null,
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Delete set", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** The sets of one finished workout, by exercise. Tap a set to correct or delete it. */
@Composable
fun WorkoutSetsDialog(
    title: String, sets: List<SetLog>, onSave: (List<SetLog>) -> Unit, onDelete: (SetLog) -> Unit, onDismiss: () -> Unit,
) {
    var editing by remember { mutableStateOf<SetLog?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (sets.isEmpty()) "No sets left in this workout." else "Tap a set to change or delete it.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                sets.groupBy { it.exerciseId }.forEach { (id, list) ->
                    val ex = Exercises.find(id) ?: return@forEach
                    Text(ex.name, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
                    list.forEachIndexed { i, set ->
                        Row(Modifier.fillMaxWidth().clickable { editing = set }.padding(vertical = 10.dp)) {
                            Text("Set ${i + 1}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(setText(set, ex), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
    )
    editing?.let { set ->
        EditSetDialog(
            set, Exercises.get(set.exerciseId), others = sets.filter { it.exerciseId == set.exerciseId && it.id != set.id },
            onSave = { onSave(it); editing = null },
            onDelete = { onDelete(set); editing = null },
            onDismiss = { editing = null },
        )
    }
}
