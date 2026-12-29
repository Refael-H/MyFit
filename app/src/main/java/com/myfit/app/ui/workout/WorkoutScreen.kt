package com.myfit.app.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import com.myfit.app.ui.components.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myfit.app.ui.components.EditSetDialog
import com.myfit.app.ui.components.ExerciseAnimation
import com.myfit.app.ui.components.ProgressBar
import com.myfit.app.ui.components.Stepper
import com.myfit.app.ui.theme.Fit
import com.myfit.app.ui.theme.OverlineStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.myfit.app.ui.components.ExerciseDetailDialog
import com.myfit.app.ui.components.setText
import com.myfit.app.ui.components.targetText
import com.myfit.app.ui.components.weightText
import com.myfit.app.ui.fmtKg
import com.myfit.app.ui.fmtRest
import com.myfit.app.ui.parseNum
import com.myfit.app.data.SetLog
import com.myfit.app.domain.Exercise
import com.myfit.app.domain.Exercises
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import com.myfit.app.ui.components.OutlinedButton
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(dayOfWeek: Int, onDone: (String) -> Unit, onBack: () -> Unit) {
    val vm: WorkoutViewModel = viewModel(factory = WorkoutViewModel.factory(dayOfWeek))
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmFinish by remember { mutableStateOf(false) }
    var addExercise by remember { mutableStateOf(false) }

    // Keep the screen awake at the gym.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // Ask once for notifications, so the rest timer can reach the watch.
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                title = { Text(s.title.ifBlank { "Workout" }) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = { TextButton(onClick = { confirmFinish = true }) { Text("Finish") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (s.restEndsAt != null) RestBanner(s, vm)
            when {
                s.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                s.blocks.isEmpty() -> Text("There's no plan for this day. Add it as a gym day on the Plan tab.", Modifier.padding(16.dp))
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(s.blocks, key = { it.plan.id }) { block -> ExerciseCard(block, s.blocks, vm) }
                    item {
                        OutlinedButton(onClick = { addExercise = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Add an exercise") }
                    }
                    item {
                        Button(onClick = { confirmFinish = true }, modifier = Modifier.fillMaxWidth()) { Text("Finish workout") }
                    }
                }
            }
        }
    }

    if (addExercise) {
        AddExerciseDialog(taken = s.blocks.map { it.exercise.id }.toSet(), onDismiss = { addExercise = false }) {
            vm.addExtra(it)
            addExercise = false
        }
    }

    if (confirmFinish) {
        val done = s.blocks.sumOf { it.sets.size }
        val planned = s.blocks.sumOf { it.plan.sets }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Finish workout?") },
            text = { Text("You've logged $done of $planned planned sets.") },
            confirmButton = {
                TextButton(onClick = { confirmFinish = false; vm.finish(onDone) }) { Text("Finish") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Keep going") } },
        )
    }
}

@Composable
private fun RestBanner(s: WorkoutUi, vm: WorkoutViewModel) {
    val end = s.restEndsAt ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(end) {
        while (true) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }
    val leftSec = ((end - now + 999) / 1000).toInt().coerceAtLeast(0)
    val onHero = Fit.colors.onHero
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Fit.colors.heroStart, Fit.colors.heroEnd))),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("REST", style = OverlineStyle, color = onHero.copy(alpha = 0.75f))
                    Text(fmtRest(leftSec), fontSize = 48.sp, fontWeight = FontWeight.Bold, color = onHero)
                }
                TextButton(onClick = { vm.addRest(15) }, colors = ButtonDefaults.textButtonColors(contentColor = onHero)) { Text("+15s") }
                Button(onClick = { vm.skipRest() }, colors = ButtonDefaults.buttonColors(containerColor = onHero, contentColor = Fit.colors.heroEnd)) { Text("Skip") }
            }
            ProgressBar(
                if (s.restTotalSec == 0) 0f else leftSec / s.restTotalSec.toFloat(),
                onHero, track = onHero.copy(alpha = 0.2f), height = 6.dp,
            )
            Text(s.restLabel, style = MaterialTheme.typography.bodySmall, color = onHero.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun ExerciseCard(block: ExerciseBlock, all: List<ExerciseBlock>, vm: WorkoutViewModel) {
    val ex = block.exercise
    val pe = block.plan
    val done = block.sets.size >= pe.sets
    var showInfo by remember { mutableStateOf(false) }
    var showSwap by remember { mutableStateOf(false) }
    var extraSet by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SetLog?>(null) }

    val last = block.sets.lastOrNull()
    var weight by remember(pe.id, block.sets.size) {
        mutableStateOf(fmtKg(last?.weightKg ?: block.rec.weightKg))
    }
    var reps by remember(pe.id, block.sets.size) {
        mutableStateOf((last?.reps ?: pe.repsMax).toString())
    }
    val step = if (ex.increment > 0f) ex.increment else 1f

    com.myfit.app.ui.components.GlassCard(padding = 0.dp) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.clickable { showInfo = true }, verticalAlignment = Alignment.CenterVertically) {
                ExerciseAnimation(ex, Modifier.size(84.dp).clip(MaterialTheme.shapes.medium), animate = !done)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(ex.name, style = MaterialTheme.typography.titleMedium)
                    Text(targetText(pe, ex), style = MaterialTheme.typography.bodySmall)
                    Text("Suggested: ${weightText(block.rec, ex)}", fontWeight = FontWeight.SemiBold)
                    Text("Tap for how-to", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(block.rec.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val from = block.swappedFrom
            if (block.extra) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Extra, just for today", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                    if (block.sets.isEmpty()) TextButton(onClick = { vm.removeExtra(block) }) { Text("Remove") }
                }
            } else if (from != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Instead of ${from.name} today", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                    if (block.sets.isEmpty()) TextButton(onClick = { vm.undoSwap(block) }) { Text("Undo") }
                }
            } else if (block.sets.isEmpty()) {
                OutlinedButton(onClick = { showSwap = true }, modifier = Modifier.fillMaxWidth()) { Text("Machine taken? Swap exercise") }
            }
            if (block.sets.isEmpty()) {
                // For logging afterwards (e.g. after a Zepp workout): one tap if it went as suggested, then fix any set.
                TextButton(onClick = { vm.logAsSuggested(block) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Did it as suggested? Log all ${pe.sets} sets")
                }
            }

            block.sets.forEachIndexed { i, set ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Set ${i + 1}", Modifier.width(56.dp), style = MaterialTheme.typography.labelLarge)
                    Text("${setText(set, ex)}  ✓", Modifier.weight(1f))
                    TextButton(onClick = { editing = set }) { Text("Edit") }
                    IconButton(onClick = { vm.deleteSet(set) }) { Icon(Icons.Filled.Close, contentDescription = "Delete set") }
                }
            }

            if (!done || extraSet) {
                Stepper(
                    value = weight, onValueChange = { weight = it },
                    label = if (ex.isBodyweight) "extra kg" else "kg",
                    step = step, decimals = true,
                )
                Stepper(
                    value = reps, onValueChange = { reps = it },
                    label = if (ex.timed) "seconds" else "reps",
                    step = if (ex.timed) 5f else 1f, decimals = false, min = 1f,
                )
                val w = parseNum(weight)
                val r = reps.toIntOrNull()
                Button(
                    onClick = {
                        vm.logSet(block, w ?: 0f, r ?: 0)
                        extraSet = false
                    },
                    enabled = w != null && w >= 0f && r != null && r > 0,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Log set ${block.sets.size + 1}", fontWeight = FontWeight.Bold) }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("All sets done ✓", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { extraSet = true }) { Text("Extra set") }
                }
            }
        }
    }

    if (showInfo) ExerciseDetailDialog(ex, pe, block.rec) { showInfo = false }
    editing?.let { set ->
        EditSetDialog(
            set, ex, others = block.sets - set,
            onSave = { vm.updateSets(it); editing = null },
            onDelete = { vm.deleteSet(set); editing = null },
            onDismiss = { editing = null },
        )
    }
    if (showSwap) SwapDialog(block, taken = all.map { it.exercise.id }.toSet(), onDismiss = { showSwap = false }) { id, always ->
        vm.swap(block, id, always)
        showSwap = false
    }
}

@Composable
private fun ExerciseRow(ex: Exercise, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseAnimation(ex, Modifier.size(64.dp).clip(MaterialTheme.shapes.small), animate = false)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(ex.name, style = MaterialTheme.typography.titleSmall)
            Text(
                ex.equipment.name.lowercase().replaceFirstChar { it.uppercase() } + " · " + ex.muscles.joinToString { it.label },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Every exercise not already in this workout, grouped by main muscle. */
@Composable
private fun AddExerciseDialog(taken: Set<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val groups = remember(taken) { Exercises.all.filter { it.id !in taken }.groupBy { it.primary }.toSortedMap() }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Add an exercise") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.forEach { (muscle, list) ->
                    item(key = muscle.name) { Text(muscle.label, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall) }
                    items(list, key = { it.id }) { ex -> ExerciseRow(ex) { onPick(ex.id) } }
                }
            }
        },
    )
}

/** Alternatives for when the machine is taken, each with its demo. */
@Composable
private fun SwapDialog(block: ExerciseBlock, taken: Set<String>, onDismiss: () -> Unit, onPick: (String, Boolean) -> Unit) {
    val alternatives = remember(block.exercise.id, taken) { Exercises.alternatives(block.exercise.id).filter { it.id !in taken } }
    var always by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Swap ${block.exercise.name}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (alternatives.isEmpty()) {
                    Text("There's no good swap for this one. Try it later in the workout, or skip it today.")
                }
                alternatives.forEach { alt ->
                    ExerciseRow(alt) { onPick(alt.id, always) }
                }
                if (alternatives.isNotEmpty()) Row(
                    Modifier.fillMaxWidth().clickable { always = !always },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = always, onCheckedChange = { always = it })
                    Text("Also change my plan from now on")
                }
            }
        },
    )
}
