package com.myfit.app.ui.plan

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.myfit.app.ui.components.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myfit.app.data.PlanDayFull
import com.myfit.app.data.PlanExercise
import com.myfit.app.domain.Exercises
import com.myfit.app.domain.Muscle
import com.myfit.app.domain.PlanGenerator
import com.myfit.app.ui.AppViewModel
import com.myfit.app.ui.components.ExerciseAnimation
import com.myfit.app.ui.components.ExerciseDetailDialog
import com.myfit.app.ui.components.Pill
import com.myfit.app.ui.components.ScreenScaffold
import com.myfit.app.ui.components.SectionCard
import com.myfit.app.ui.theme.OverlineStyle
import androidx.compose.foundation.layout.Spacer
import com.myfit.app.ui.components.FilledTonalButton
import androidx.compose.ui.draw.clip
import com.myfit.app.ui.components.targetText
import com.myfit.app.ui.components.weightText
import com.myfit.app.ui.dayName
import com.myfit.app.ui.fmtRest
import com.myfit.app.ui.fmtTime
import com.myfit.app.ui.fmtKg
import com.myfit.app.data.SetLog
import com.myfit.app.domain.Equipment
import com.myfit.app.domain.Exercise
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.alpha

@Composable
fun PlanScreen(vm: AppViewModel, onStartWorkout: (Int) -> Unit) {
    val schedule by vm.schedule.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val recs by vm.recommendations.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val lastSets by vm.lastSets.collectAsStateWithLifecycle()
    val soreByDay by vm.sore.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var detail by remember { mutableStateOf<PlanExercise?>(null) }

    ScreenScaffold(
        title = "Plan",
        subtitle = profile?.let { "${it.goal.label} · ${it.experience.label.substringBefore(" (")}" },
    ) {
        item {
            SectionCard("Gym days", action = {
                Pill("${schedule.size} / week", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
            }) {
                for (day in com.myfit.app.domain.Week.DAYS) {
                    val slot = schedule.find { it.dayOfWeek == day }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            dayName(day), Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (slot != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (slot != null) {
                            FilledTonalButton(onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m -> vm.setSlot(day, h * 60 + m) },
                                    slot.minuteOfDay / 60, slot.minuteOfDay % 60, true,
                                ).show()
                            }) { Text(fmtTime(slot.minuteOfDay)) }
                            Spacer(Modifier.width(12.dp))
                        }
                        Switch(
                            checked = slot != null,
                            onCheckedChange = { on -> vm.setSlot(day, if (on) 18 * 60 else null) },
                        )
                    }
                }
                Text(
                    PlanGenerator.splitName(schedule.size) +
                        (profile?.let { " · rest between exercises ${fmtRest(PlanGenerator.restBetweenExercises(it.goal))}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(plan, key = { it.day.dayOfWeek }) { day ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${dayName(day.day.dayOfWeek)} ${day.slot?.let { fmtTime(it.minuteOfDay) } ?: ""}".uppercase(),
                            style = OverlineStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(day.day.title, style = MaterialTheme.typography.titleLarge)
                    }
                    Button(onClick = { onStartWorkout(day.day.dayOfWeek) }) { Text("Start") }
                }
                recoveryNote(day, plan)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val sore = soreByDay[day.day.dayOfWeek].orEmpty()
                SoreMuscles(day, sore) { vm.setSore(day.day.dayOfWeek, it) }
                day.exercises.forEach { pe ->
                    val ex = Exercises.find(pe.exerciseId) ?: return@forEach
                    val skipped = ex.hits(sore)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .alpha(if (skipped) 0.4f else 1f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { detail = pe }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExerciseAnimation(ex, Modifier.size(56.dp).clip(MaterialTheme.shapes.medium), animate = false)
                        Column(Modifier.padding(start = 14.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(ex.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(targetText(pe, ex), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            lastSets[ex.id]?.let {
                                Text("Last: ${lastSetText(it, ex)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (skipped) Pill("Skipped", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
                        else Pill(weightText(recs[pe.id], ex), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
    detail?.let { pe ->
        val ex = Exercises.find(pe.exerciseId)
        if (ex != null) ExerciseDetailDialog(ex, pe, recs[pe.id]) { detail = null }
    }
}

/** "60 kg × 8", "12 kg each × 10", "12 reps" or "45 sec". */
private fun lastSetText(set: SetLog, ex: Exercise): String {
    val amount = if (ex.timed) "${set.reps} sec" else "${set.reps} reps"
    return when {
        set.weightKg == 0f -> amount
        ex.equipment == Equipment.DUMBBELL -> "${fmtKg(set.weightKg)} kg each × ${set.reps}"
        ex.timed -> "${fmtKg(set.weightKg)} kg × $amount"
        else -> "${fmtKg(set.weightKg)} kg × ${set.reps}"
    }
}

/** A drop-down to tick sore muscles; their exercises are skipped in a temporary plan until this workout is done. */
@Composable
private fun SoreMuscles(day: PlanDayFull, sore: Set<Muscle>, onChange: (Set<Muscle>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val worked = day.exercises.mapNotNull { Exercises.find(it.exerciseId) }.flatMap { it.muscles }.toSet()
    val options = Muscle.entries.filter { it in worked || it in sore }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
            TextButton(onClick = { open = true }) {
                Text(if (sore.isEmpty()) "Sore muscles?" else "Sore: ${sore.sortedBy { it.ordinal }.joinToString { it.label }}")
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { m ->
                    DropdownMenuItem(
                        text = { Text(m.label) },
                        leadingIcon = { Checkbox(checked = m in sore, onCheckedChange = null) },
                        onClick = { onChange(if (m in sore) sore - m else sore + m) },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (sore.isNotEmpty()) TextButton(onClick = { onChange(emptySet()) }) { Text("Full plan") }
    }
    if (sore.isNotEmpty()) {
        Text(
            "Temporary plan: exercises for sore muscles are skipped until you finish this workout.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * How long until the same main muscles are trained again.
 * Under 48 h is flagged, because muscles need about 2 days to recover.
 */
private fun recoveryNote(day: PlanDayFull, plan: List<PlanDayFull>): String? {
    if (plan.size < 2) return null
    fun muscles(d: PlanDayFull): Set<Muscle> =
        d.exercises.mapNotNull { Exercises.find(it.exerciseId)?.primary }.filter { it != Muscle.CORE }.toSet()

    val mine = muscles(day)
    val start = day.day.dayOfWeek
    for (offset in 1..7) {
        val d = (start - 1 + offset) % 7 + 1
        val other = plan.find { it.day.dayOfWeek == d } ?: continue
        if (other.day.dayOfWeek == start && offset < 7) continue
        if (muscles(other).intersect(mine).isEmpty() && offset < 7) continue
        val minutes = offset * 24 * 60 + (other.slot?.minuteOfDay ?: 0) - (day.slot?.minuteOfDay ?: 0)
        val hours = minutes / 60
        return if (hours < 48) "⚠ Same muscles again in ${hours}h. 48h+ is better for recovery."
        else "Same muscles rest ${hours}h before the next session"
    }
    return null
}
