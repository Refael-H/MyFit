package com.myfit.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.clickable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myfit.app.R
import com.myfit.app.data.PlanExercise
import com.myfit.app.domain.Equipment
import com.myfit.app.domain.Exercise
import com.myfit.app.domain.Recommendation
import com.myfit.app.ui.AppViewModel
import com.myfit.app.ui.HealthState
import com.myfit.app.ui.fmtKg
import com.myfit.app.ui.fmtRest
import com.myfit.app.ui.theme.OverlineStyle

/**
 * Standard tab screen: a large title (and optional subtitle / trailing action), then scrolling content.
 * [header] sits under the title, e.g. a segmented switch.
 */
@Composable
fun ScreenScaffold(
    title: String,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    bottomPadding: Dp = 24.dp,
    listState: androidx.compose.foundation.lazy.LazyListState? = null,
    content: LazyListScope.() -> Unit,
) {
    val state = listState ?: androidx.compose.foundation.lazy.rememberLazyListState()
    Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "screen-header") {
                Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Leaves room on the right for the floating menu button.
                    Row(Modifier.padding(end = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (subtitle != null) {
                                Text(subtitle.uppercase(), style = OverlineStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(title, style = MaterialTheme.typography.headlineMedium)
                        }
                        action?.invoke()
                    }
                    header?.invoke()
                }
            }
            content()
        }
    }
}

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(modifier) {
        if (title != null || action != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (title != null) Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                else Spacer(Modifier.weight(1f))
                action?.invoke(this)
            }
        }
        content()
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Color.Unspecified) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = valueColor)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Rounded bar with an animated fill. No end marker, unlike the Material default. */
@Composable
fun ProgressBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(600), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (f > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(CircleShape).background(color))
    }
}

/** Circular progress ring with content in the middle (used for calories). */
@Composable
fun Ring(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 12.dp,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    content: @Composable () -> Unit,
) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(800), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val d = size.minDimension - w
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(track, 0f, 360f, false, topLeft, Size(d, d), style = Stroke(w))
            if (f > 0f) drawArc(color, -90f, 360f * f, false, topLeft, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Small rounded label, e.g. "Done" or "Rest day". */
@Composable
fun Pill(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = content,
    )
}

/** Centered message for empty sections, with an optional button. */
@Composable
fun EmptyState(title: String, body: String, button: String? = null, onClick: () -> Unit = {}) {
    SectionCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_sparkle), contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(
                body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (button != null) {
                Spacer(Modifier.height(16.dp))
                FilledTonalButton(onClick = onClick) { Text(button) }
            }
        }
    }
}

/**
 * − [value] + control with large touch targets, for use at the gym.
 * The buttons are 52 dp and have spoken names.
 */
@Composable
fun Stepper(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    step: Float,
    decimals: Boolean,
    modifier: Modifier = Modifier,
    min: Float = 0f,
) {
    fun parse(s: String) = s.replace(',', '.').toFloatOrNull()
    fun fmt(x: Float) = if (decimals) fmtKg(x) else x.toInt().toString()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilledTonalIconButton(
            onClick = { onValueChange(fmt(((parse(value) ?: min) - step).coerceAtLeast(min))) },
            modifier = Modifier.size(52.dp),
        ) { Icon(painterResource(R.drawable.ic_remove), contentDescription = "Decrease $label") }
        OutlinedTextField(
            value = value,
            onValueChange = { v -> onValueChange(if (decimals) v else v.filter(Char::isDigit)) },
            label = { Text(label) },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.weight(1f),
        )
        FilledTonalIconButton(
            onClick = { onValueChange(fmt((parse(value) ?: min) + step)) },
            modifier = Modifier.size(52.dp),
        ) { Icon(Icons.Filled.Add, contentDescription = "Increase $label") }
    }
}

fun targetText(pe: PlanExercise, ex: Exercise): String {
    val unit = if (ex.timed) "sec" else "reps"
    return "${pe.sets} × ${pe.repsMin}–${pe.repsMax} $unit · rest ${fmtRest(pe.restSec)}"
}

fun weightText(rec: Recommendation?, ex: Exercise): String = when {
    ex.isBodyweight && (rec == null || rec.weightKg == 0f) -> "Body weight"
    rec == null -> "—"
    ex.equipment == Equipment.DUMBBELL -> "${fmtKg(rec.weightKg)} kg each"
    else -> "${fmtKg(rec.weightKg)} kg"
}

/** "850 kg" below a tonne, "1.2 t" above. */
fun fmtVolume(kg: Double): String =
    if (kg < 1000) "${kg.toInt()} kg" else "${fmtKg((kg / 1000).toFloat())} t"

/**
 * Health Connect status. The full version (Today) shows the watch numbers;
 * the compact one (Profile tab) only shows the connection and a permissions button.
 */
@Composable
fun HealthConnectCard(vm: AppViewModel, compact: Boolean = false) {
    val context = LocalContext.current
    val state by vm.healthState.collectAsStateWithLifecycle()
    val data by vm.healthData.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        vm.refreshHealth()
    }

    SectionCard(
        if (compact) "Health Connect" else "Watch",
        action = if (!compact && state == HealthState.CONNECTED) {
            {
                if (syncing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else TextButton(onClick = { vm.refreshHealth() }) { Text("Sync") }
            }
        } else null,
    ) {
        when (state) {
            HealthState.CHECKING -> Text("Checking Health Connect…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            HealthState.UNAVAILABLE -> Text("Health Connect isn't available on this phone.")
            HealthState.NEEDS_INSTALL -> {
                Text("Install Health Connect from the Play Store to bring in your Amazfit data.")
                Button(onClick = { context.startActivity(vm.health.installIntent()) }) { Text("Install Health Connect") }
            }
            HealthState.NOT_CONNECTED -> {
                Text("Connect to read steps, sleep, heart rate and weigh-ins from your Amazfit Balance 2.")
                Text(
                    "In the Zepp app, turn on syncing to Health Connect first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { launcher.launch(vm.health.permissions) }) { Text("Connect") }
            }
            HealthState.CONNECTED -> {
                if (compact) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Connected · syncing with Zepp",
                            Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = { launcher.launch(vm.health.permissions) }) { Text("Permissions") }
                    }
                } else {
                    val canReadWorkouts by vm.canReadWorkouts.collectAsStateWithLifecycle()
                    if (!canReadWorkouts) {
                        Text(
                            "New: MyFit can pull your Zepp workouts (time, heart rate, calories). Allow it once:",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        FilledTonalButton(onClick = { launcher.launch(vm.health.permissions) }) { Text("Allow Zepp workouts") }
                    }
                    val d = data
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Steps", d?.stepsToday?.let { "%,d".format(it) } ?: "—")
                        Stat("Sleep", d?.sleepLastNight?.let { "${it.toHours()}h ${it.toMinutes() % 60}m" } ?: "—")
                        Stat("Resting HR", d?.restingHr?.let { "$it" } ?: "—")
                        Stat("Active kcal", d?.activeKcalToday?.toInt()?.toString() ?: "—")
                    }
                    if (d?.stepsSource != null) {
                        var pick by remember { mutableStateOf(false) }
                        val at = d.stepsAt?.atZone(java.time.ZoneId.systemDefault())?.toLocalTime()
                            ?.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Steps from ${d.stepsSource}" + (at?.let { " · last sync $it" } ?: ""),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (d.stepSources.size > 1) TextButton(onClick = { pick = true }) { Text("Change") }
                        }
                        Text(
                            "Your watch counts live, and Zepp sends steps to Health Connect every so often, so the watch can be a little ahead. Press Sync to catch up.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (pick) StepSourceDialog(d, vm) { pick = false }
                    }
                }
            }
        }
    }
}

/** Exercise demo, coaching cues and today's target. */
@Composable
fun ExerciseDetailDialog(ex: Exercise, pe: PlanExercise?, rec: Recommendation?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text(ex.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExerciseAnimation(ex, Modifier.fillMaxWidth().height(220.dp).clip(MaterialTheme.shapes.medium))
                Text("Works: " + ex.muscles.joinToString { it.label }, style = MaterialTheme.typography.bodySmall)
                if (pe != null) Text(targetText(pe, ex), fontWeight = FontWeight.SemiBold)
                if (rec != null) {
                    Text("Suggested: ${weightText(rec, ex)}", fontWeight = FontWeight.SemiBold)
                    Text(rec.note, style = MaterialTheme.typography.bodySmall)
                }
                Text("How to", style = MaterialTheme.typography.titleSmall)
                ex.cues.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
        },
    )
}

/** Pick which app's step count to show (watch, phone, …), with today's count from each. */
@Composable
private fun StepSourceDialog(d: com.myfit.app.health.HealthSnapshot, vm: AppViewModel, onDismiss: () -> Unit) {
    val current by vm.stepSource.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Count steps from") },
        text = {
            Column {
                d.stepSources.forEach { s ->
                    val selected = current == s.pkg || (current == null && s.label == d.stepsSource)
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.setStepSource(s.pkg); onDismiss() }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(s.label, Modifier.padding(start = 8.dp).weight(1f))
                        Text("%,d".format(s.steps), fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    "Health Connect gets steps from more than one app. Pick your watch to match what it shows.",
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
