package com.myfit.app.ui.progress

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myfit.app.data.SetLog
import com.myfit.app.data.WorkoutSession
import com.myfit.app.domain.Exercise
import com.myfit.app.domain.Exercises
import com.myfit.app.domain.Progression
import com.myfit.app.ui.AppViewModel
import com.myfit.app.ui.body.BodyScreen
import com.myfit.app.ui.components.ChartSeries
import com.myfit.app.ui.components.EmptyState
import com.myfit.app.ui.components.ExerciseAnimation
import com.myfit.app.ui.components.LineChart
import com.myfit.app.ui.components.ScreenScaffold
import com.myfit.app.ui.components.SectionCard
import com.myfit.app.ui.components.Stat
import com.myfit.app.ui.components.WorkoutSetsDialog
import com.myfit.app.ui.components.fmtVolume
import com.myfit.app.ui.epochDayOf
import com.myfit.app.ui.fmtDate
import com.myfit.app.ui.fmtKg
import com.myfit.app.ui.fmtShortDate
import java.time.LocalDate

/** Progress tab: Lifts and Body, switched with a segmented control. */
@Composable
fun ProgressScreen(vm: AppViewModel, onOpenTab: (String) -> Unit) {
    val showBody by vm.bodySection.collectAsStateWithLifecycle()
    val header = @Composable { SectionSwitch(showBody) { vm.showBody(it) } }
    if (showBody) BodyScreen(vm, header) else LiftsSection(vm, header, onOpenTab)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SectionSwitch(showBody: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf(false to "Lifts", true to "Body").forEachIndexed { i, (body, label) ->
            SegmentedButton(
                selected = showBody == body,
                onClick = { onChange(body) },
                shape = SegmentedButtonDefaults.itemShape(i, 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) { Text(label) }
        }
    }
}

@Composable
private fun LiftsSection(vm: AppViewModel, header: @Composable () -> Unit, onOpenTab: (String) -> Unit) {
    val sets by vm.sets.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val byExercise = remember(sets) {
        sets.groupBy { it.exerciseId }
            .mapNotNull { (id, list) -> Exercises.find(id)?.let { it to list } }
            .sortedByDescending { (_, list) -> list.maxOf { it.loggedAt } }
    }
    val setsBySession = remember(sets) { sets.groupBy { it.sessionId } }
    /** Open "fix sets" dialog: the workout, and one exercise id if it was opened from that exercise. */
    var fixing by remember { mutableStateOf<Pair<Long, String?>?>(null) }
    fixing?.let { (sessionId, exId) ->
        val session = sessions.find { it.id == sessionId }
        WorkoutSetsDialog(
            title = session?.let { "${it.title}, ${fmtDate(it.epochDay)}" } ?: "Workout",
            sets = setsBySession[sessionId].orEmpty().filter { exId == null || it.exerciseId == exId },
            onSave = vm::updateSets, onDelete = vm::deleteSet, onDismiss = { fixing = null },
        )
    }

    ScreenScaffold(title = "Progress", header = header) {
        item {
            val today = LocalDate.now()
            val weekStart = com.myfit.app.domain.Week.start(today).toEpochDay()
            val volume = sets.sumOf { (it.weightKg * it.reps).toDouble() }
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("Workouts", sessions.size.toString())
                    Stat("This week", sessions.count { it.epochDay >= weekStart }.toString())
                    Stat("Sets", sets.size.toString())
                    Stat("Lifted", fmtVolume(volume))
                }
            }
        }

        if (byExercise.isEmpty()) {
            item {
                EmptyState(
                    "No lifts yet",
                    "Finish your first workout and each exercise gets its own strength chart here.",
                    "Go to today's workout",
                ) { onOpenTab("today") }
            }
        } else {
            item { SectionLabel("Exercises") }
            items(byExercise, key = { it.first.id }) { (ex, list) -> ExerciseProgressCard(ex, list) { fixing = it to ex.id } }
        }

        if (sessions.isNotEmpty()) {
            item { SectionLabel("Workout history") }
            item {
                SectionCard {
                    Text("Tap a workout to fix its sets.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    sessions.take(50).forEachIndexed { i, s ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SessionRow(s, setsBySession[s.id].orEmpty()) { fixing = s.id to null }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, Modifier.padding(top = 6.dp, start = 4.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun ExerciseProgressCard(ex: Exercise, sets: List<SetLog>, onFix: (Long) -> Unit) {
    var expanded by rememberSaveable(ex.id) { mutableStateOf(false) }
    val bodyweight = sets.all { it.weightKg == 0f }
    // One point per session: best estimated 1-rep max, or most reps for body-weight work.
    val perSession = sets.groupBy { it.sessionId }.values.map { s ->
        val day = epochDayOf(s.first().loggedAt)
        val score = if (bodyweight) s.maxOf { it.reps }.toFloat() else s.maxOf { Progression.e1rm(it.weightKg, it.reps) }
        day to score
    }.sortedBy { it.first }
    val best = sets.maxByOrNull { if (bodyweight) it.reps.toFloat() else Progression.e1rm(it.weightKg, it.reps) }

    SectionCard(modifier = Modifier.clip(MaterialTheme.shapes.large).clickable { expanded = !expanded }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExerciseAnimation(ex, Modifier.size(52.dp).clip(MaterialTheme.shapes.small), animate = false)
            Column(Modifier.padding(start = 14.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(ex.name, style = MaterialTheme.typography.titleSmall)
                if (best != null) {
                    val unit = if (ex.timed) "s" else ""
                    val bestText = if (best.weightKg == 0f) "${best.reps}$unit" else "${fmtKg(best.weightKg)} kg × ${best.reps}"
                    Text(
                        "Best $bestText" + if (!bodyweight) " · 1RM ~${fmtKg(Progression.e1rm(best.weightKg, best.reps))} kg" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("${perSession.size} sessions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Hide chart" else "Show chart",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedVisibility(expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LineChart(
                    series = listOf(
                        ChartSeries(perSession.map { Offset(it.first.toFloat(), it.second) }, MaterialTheme.colorScheme.primary, showDots = true),
                    ),
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    formatY = { fmtKg(Math.round(it).toFloat()) },
                    formatX = { fmtShortDate(it.toLong()) },
                )
                Text(
                    if (bodyweight) "Most reps per session" else "Estimated 1-rep max per session (kg)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                sets.groupBy { it.sessionId }.values.reversed().take(5).forEach { s ->
                    Text(
                        fmtDate(epochDayOf(s.first().loggedAt)) + ":  " +
                            s.joinToString("  ") { if (it.weightKg == 0f) "${it.reps}" else "${fmtKg(it.weightKg)}×${it.reps}" },
                        Modifier.fillMaxWidth().clickable(onClickLabel = "Fix these sets") { onFix(s.first().sessionId) }.padding(vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionRow(s: WorkoutSession, sets: List<SetLog>, onClick: () -> Unit) {
    val volume = sets.sumOf { (it.weightKg * it.reps).toDouble() }
    val minutes = s.finishedAt?.let { (it - s.startedAt) / 60_000 }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(s.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(fmtDate(s.epochDay), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "${sets.size} sets · ${fmtVolume(volume)}" + (minutes?.let { " · $it min" } ?: "") +
                (s.avgHr?.let { "\n♥ $it bpm avg" + (s.maxHr?.let { m -> ", $m max" } ?: "") } ?: "") +
                (s.kcal?.let { " · $it kcal" } ?: ""),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
