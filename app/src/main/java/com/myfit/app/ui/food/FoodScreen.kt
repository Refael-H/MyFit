package com.myfit.app.ui.food

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import com.myfit.app.ui.components.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import com.myfit.app.ui.components.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import com.myfit.app.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import com.myfit.app.ui.fmtKg
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myfit.app.R
import com.myfit.app.ai.MealEstimate
import com.myfit.app.data.DayTotal
import com.myfit.app.data.FoodEntry
import com.myfit.app.domain.MealType
import com.myfit.app.domain.NutritionTargets
import com.myfit.app.ui.AppViewModel
import com.myfit.app.ui.components.ProgressBar
import com.myfit.app.ui.components.Ring
import com.myfit.app.ui.components.ScreenScaffold
import com.myfit.app.ui.components.SectionCard
import com.myfit.app.ui.fmtDate
import com.myfit.app.ui.fmtShortDate
import com.myfit.app.ui.parseNum
import com.myfit.app.ui.theme.Fit
import java.io.File
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun FoodScreen(appVm: AppViewModel, onOpenProfile: () -> Unit) {
    val vm: FoodViewModel = viewModel(factory = FoodViewModel.Factory)
    val day by vm.day.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val targets by appVm.targets.collectAsStateWithLifecycle()
    val totals by appVm.dayTotals.collectAsStateWithLifecycle()
    val health by appVm.healthData.collectAsStateWithLifecycle()
    val apiKey by appVm.apiKey.collectAsStateWithLifecycle()
    val aiProvider by appVm.aiProvider.collectAsStateWithLifecycle()
    val profile by appVm.profile.collectAsStateWithLifecycle()
    val today = LocalDate.now().toEpochDay()
    val context = LocalContext.current
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val draft by vm.draft.collectAsStateWithLifecycle()
    // A copied food line opens in manual entry: scroll up to the Add food card.
    LaunchedEffect(draft) { if (draft != null) listState.animateScrollToItem(2) }

    ScreenScaffold(
        title = "Food",
        listState = listState,
        subtitle = when (day) {
            today -> "Today"
            today - 1 -> "Yesterday"
            else -> fmtDate(day)
        },
        action = {
            Row {
                FilledTonalIconButton(onClick = { vm.shiftDay(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalIconButton(onClick = { vm.shiftDay(1) }, enabled = day < today) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                }
            }
        },
    ) {
        item {
            val burned = if (day == today) health?.activeKcalToday?.roundToInt() else null
            val dayLabel = when (day) {
                today -> "today"
                today - 1 -> "yesterday"
                else -> "on ${fmtDate(day)}"
            }
            DaySummary(entries, targets, burned, onOpenProfile) {
                copyForAi(context, foodSummaryForAi(dayLabel, entries, targets, profile?.goal?.label, burned))
            }
        }

        item { AddFoodCard(vm, hasKey = apiKey.isNotBlank(), aiName = aiProvider.label, onOpenProfile = onOpenProfile) }

        if (saved.isNotEmpty()) item { SavedMealsCard(vm) }

        MealType.entries.forEach { type ->
            val list = entries.filter { it.meal == type }
            if (list.isNotEmpty()) item(key = "meal-$type") { MealSection(type, list, vm) }
        }

        item { WeekCard(totals, targets?.kcal, today) }
    }
}

@Composable
private fun DaySummary(
    entries: List<FoodEntry>, targets: NutritionTargets?, burnedKcal: Int?, onOpenProfile: () -> Unit, onCopy: () -> Unit,
) {
    val kcal = entries.sumOf { it.kcal }
    val p = entries.sumOf { it.proteinG.toDouble() }.toFloat()
    val c = entries.sumOf { it.carbsG.toDouble() }.toFloat()
    val f = entries.sumOf { it.fatG.toDouble() }.toFloat()

    SectionCard {
        if (targets == null) {
            Text("$kcal kcal eaten", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Log a weigh-in on Progress → Body to get daily targets.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onOpenProfile) { Text("Open Me") }
                if (entries.isNotEmpty()) OutlinedButton(onClick = onCopy) { Text("Copy for AI") }
            }
            return@SectionCard
        }
        val left = targets.kcal - kcal
        val over = left < 0
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Ring(
                fraction = kcal / targets.kcal.toFloat(),
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(132.dp),
                stroke = 14.dp,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${abs(left)}", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        if (over) "kcal over" else "kcal left",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SummaryLine("Eaten", "$kcal kcal")
                SummaryLine("Target", "${targets.kcal} kcal")
                if (burnedKcal != null) SummaryLine("Watch", "$burnedKcal active")
            }
        }
        MacroBar("Protein", p, targets.proteinG.toFloat(), Fit.colors.protein)
        MacroBar("Carbs", c, targets.carbsG.toFloat(), Fit.colors.carbs)
        MacroBar("Fat", f, targets.fatG.toFloat(), Fit.colors.fat)
        if (burnedKcal != null) {
            Text(
                "Watch calories are already counted in your target.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onCopy, modifier = Modifier.fillMaxWidth()) { Text("Copy totals to ask an AI for a meal") }
    }
}

/** Plain text of the day's food, targets and what's left, ready to paste into any AI chat. */
private fun foodSummaryForAi(
    dayLabel: String, entries: List<FoodEntry>, targets: NutritionTargets?, goal: String?, burnedKcal: Int?,
): String {
    val kcal = entries.sumOf { it.kcal }
    val p = entries.sumOf { it.proteinG.toDouble() }.roundToInt()
    val c = entries.sumOf { it.carbsG.toDouble() }.roundToInt()
    val f = entries.sumOf { it.fatG.toDouble() }.roundToInt()
    fun line(name: String, eaten: Int, target: Int?, unit: String): String {
        if (target == null) return "- $name: $eaten $unit eaten"
        val left = target - eaten
        return "- $name: $eaten of $target $unit eaten (" + (if (left >= 0) "$left $unit left" else "${-left} $unit over") + ")"
    }
    return buildString {
        appendLine("My food log $dayLabel:")
        appendLine(line("Calories", kcal, targets?.kcal, "kcal"))
        appendLine(line("Protein", p, targets?.proteinG, "g"))
        appendLine(line("Carbs", c, targets?.carbsG, "g"))
        appendLine(line("Fat", f, targets?.fatG, "g"))
        if (burnedKcal != null) appendLine("- Active calories from my watch: $burnedKcal kcal (already included in the targets)")
        if (entries.isNotEmpty()) {
            appendLine()
            appendLine("What I've eaten:")
            entries.sortedBy { it.createdAt }.forEach {
                appendLine("- ${it.meal.label}: ${it.title} (${it.kcal} kcal, P ${it.proteinG.roundToInt()} g, C ${it.carbsG.roundToInt()} g, F ${it.fatG.roundToInt()} g)")
            }
        }
        appendLine()
        if (goal != null) appendLine("My goal: $goal.")
        append(
            if (targets != null) "Suggest a meal that fits what I have left, especially the protein."
            else "Suggest a balanced, high-protein meal.",
        )
    }
}

private fun copyForAi(context: android.content.Context, text: String) {
    val cm = context.getSystemService(android.content.ClipboardManager::class.java)
    cm.setPrimaryClip(android.content.ClipData.newPlainText("MyFit food totals", text))
    // Android 13+ shows its own "Copied" confirmation.
    if (android.os.Build.VERSION.SDK_INT < 33) {
        android.widget.Toast.makeText(context, "Copied. Paste it into any AI chat.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MacroBar(label: String, value: Float, target: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(
                "${value.roundToInt()} / ${target.roundToInt()} g",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgressBar(
            if (target <= 0f) 0f else value / target,
            if (value > target * 1.05f) MaterialTheme.colorScheme.error else color,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddFoodCard(vm: FoodViewModel, hasKey: Boolean, aiName: String, onOpenProfile: () -> Unit) {
    val context = LocalContext.current
    val meal by vm.meal.collectAsStateWithLifecycle()
    val est by vm.estimate.collectAsStateWithLifecycle()
    val photo by vm.photo.collectAsStateWithLifecycle()
    var description by rememberSaveable { mutableStateOf("") }
    var manual by rememberSaveable { mutableStateOf(false) }

    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) vm.setPhoto(context, uri)
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setPhoto(context, uri)
    }

    SectionCard("Add food") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MealType.entries.forEach { m ->
                FilterChip(
                    selected = meal == m,
                    onClick = { vm.setMeal(m) },
                    label = { Text(m.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        val result = est.result
        if (result != null) {
            EstimateResult(vm, result)
            return@SectionCard
        }

        if (!hasKey) {
            // One clear setup step instead of a disabled form.
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(painterResource(R.drawable.ic_sparkle), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Estimate meals with AI", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "Describe a meal or snap a photo and get calories and macros. Needs an API key from Claude, Gemini or ChatGPT (a few cents a meal or less).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                    Button(onClick = onOpenProfile) { Text("Add API key") }
                }
            }
        } else {
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("What did you eat?") },
                placeholder = { Text("e.g. 2 eggs, 2 slices of toast with butter, coffee with milk") },
                minLines = 2,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )

            val p = photo
            if (p != null) {
                Box {
                    Image(
                        p, contentDescription = "Meal photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(200.dp).clip(MaterialTheme.shapes.medium),
                    )
                    FilledTonalIconButton(
                        onClick = { vm.clearPhoto() },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    ) { Icon(Icons.Filled.Close, contentDescription = "Remove photo") }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
                        val file = File(dir, "meal.jpg")
                        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                        cameraUri = uri
                        takePicture.launch(uri)
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(painterResource(R.drawable.ic_camera), contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Camera")
                }
                OutlinedButton(
                    onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(painterResource(R.drawable.ic_image), contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gallery")
                }
            }

            if (est.busy) {
                Row(
                    Modifier.fillMaxWidth().height(52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("$aiName is estimating…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Button(
                    onClick = { vm.estimate(description) },
                    enabled = description.isNotBlank() || photo != null,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_sparkle), contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Estimate with $aiName")
                }
            }
        }
        est.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        TextButton(onClick = { manual = !manual }) { Text(if (manual) "Hide manual entry" else "Enter numbers myself") }
        AnimatedVisibility(manual) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { ManualEntry(vm) { manual = false } }
        }
        val draft by vm.draft.collectAsStateWithLifecycle()
        LaunchedEffect(draft) { if (draft != null) manual = true }
    }

    // Clear the description once a meal was added to the log.
    val loggedCount by vm.loggedCount.collectAsStateWithLifecycle()
    LaunchedEffect(loggedCount) { if (loggedCount > 0) description = "" }
}

@Composable
private fun EstimateResult(vm: FoodViewModel, r: MealEstimate) {
    var title by rememberSaveable(r.title) { mutableStateOf(r.title) }
    var save by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            title, { title = it }, label = { Text("Meal name") }, singleLine = true,
            shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(),
        )
        r.items.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "${item.portion} · P ${item.proteinG.roundToInt()} · C ${item.carbsG.roundToInt()} · F ${item.fatG.roundToInt()} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("${item.kcal}", style = MaterialTheme.typography.titleMedium)
                Text(" kcal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = { vm.removeItem(i) }) { Icon(Icons.Filled.Close, contentDescription = "Remove ${item.name}") }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${r.kcal}", style = MaterialTheme.typography.headlineSmall)
            Text(" kcal", Modifier.padding(bottom = 3.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            MacroDot("P", r.proteinG, Fit.colors.protein)
            Spacer(Modifier.width(10.dp))
            MacroDot("C", r.carbsG, Fit.colors.carbs)
            Spacer(Modifier.width(10.dp))
            MacroDot("F", r.fatG, Fit.colors.fat)
        }
        if (r.notes.isNotBlank()) {
            Text(r.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InputChip(selected = false, onClick = { vm.scale(0.5f) }, label = { Text("Ate half") })
            InputChip(selected = false, onClick = { vm.scale(1.5f) }, label = { Text("×1.5") })
            InputChip(selected = false, onClick = { vm.scale(2f) }, label = { Text("×2") })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = save, onCheckedChange = { save = it })
            Text("Also save to favourites")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.logEstimate(title, save) }, modifier = Modifier.weight(1f)) { Text("Add to log") }
            OutlinedButton(onClick = { vm.discardEstimate() }) { Text("Discard") }
        }
    }
}

@Composable
private fun MacroDot(label: String, grams: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text("$label ${grams.roundToInt()}g", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ManualEntry(vm: FoodViewModel, onDone: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var p by rememberSaveable { mutableStateOf("") }
    var c by rememberSaveable { mutableStateOf("") }
    var f by rememberSaveable { mutableStateOf("") }
    val numbers = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val shape = MaterialTheme.shapes.medium
    val draft by vm.draft.collectAsStateWithLifecycle()
    LaunchedEffect(draft) {
        val d = draft ?: return@LaunchedEffect
        title = d.title
        kcal = d.kcal.toString()
        p = fmtKg(d.proteinG)
        c = fmtKg(d.carbsG)
        f = fmtKg(d.fatG)
        vm.draftShown()
    }

    OutlinedTextField(title, { title = it }, label = { Text("Name") }, singleLine = true, shape = shape, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(kcal, { kcal = it }, label = { Text("kcal") }, singleLine = true, keyboardOptions = numbers, shape = shape, modifier = Modifier.weight(1f))
        OutlinedTextField(p, { p = it }, label = { Text("Protein") }, singleLine = true, keyboardOptions = numbers, shape = shape, modifier = Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(c, { c = it }, label = { Text("Carbs") }, singleLine = true, keyboardOptions = numbers, shape = shape, modifier = Modifier.weight(1f))
        OutlinedTextField(f, { f = it }, label = { Text("Fat") }, singleLine = true, keyboardOptions = numbers, shape = shape, modifier = Modifier.weight(1f))
    }
    Text("Grams for protein, carbs and fat. Leave them empty if you don't know.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val k = parseNum(kcal)
    Button(
        onClick = {
            vm.logManual(title, k!!.roundToInt(), parseNum(p) ?: 0f, parseNum(c) ?: 0f, parseNum(f) ?: 0f)
            onDone()
        },
        enabled = k != null && k > 0f,
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Add to log") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedMealsCard(vm: FoodViewModel) {
    val saved by vm.saved.collectAsStateWithLifecycle()
    val meal by vm.meal.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }

    SectionCard(
        "Favourites",
        action = { TextButton(onClick = { editing = !editing }) { Text(if (editing) "Done" else "Edit") } },
    ) {
        Text(
            if (editing) "Tap ✕ to remove a favourite." else "Tap to add to ${meal.label.lowercase()}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            saved.forEach { m ->
                InputChip(
                    selected = false,
                    onClick = { if (editing) vm.deleteSaved(m) else vm.logSaved(m) },
                    label = { Text("${m.title} · ${m.kcal}") },
                    trailingIcon = if (editing) {
                        { Icon(Icons.Filled.Close, contentDescription = "Remove ${m.title}", Modifier.size(16.dp)) }
                    } else null,
                )
            }
        }
    }
}

@Composable
private fun MealSection(type: MealType, list: List<FoodEntry>, vm: FoodViewModel) {
    var toDelete by remember { mutableStateOf<FoodEntry?>(null) }
    var toEdit by remember { mutableStateOf<FoodEntry?>(null) }
    SectionCard(type.label, action = {
        Text("${list.sumOf { it.kcal }} kcal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }) {
        list.forEachIndexed { i, e ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClickLabel = "Edit meal") { toEdit = e },
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(e.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "${e.kcal} kcal · P ${e.proteinG.roundToInt()} · C ${e.carbsG.roundToInt()} · F ${e.fatG.roundToInt()} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { vm.saveEntryAsFavorite(e) }) {
                    Icon(Icons.Filled.Star, contentDescription = "Save ${e.title} to favourites", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { toDelete = e }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete ${e.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    toEdit?.let { e ->
        EditMealDialog(
            e,
            onSave = { title, items -> vm.updateEntry(e, title, items); toEdit = null },
            onCopy = { vm.copyToManual(e); toEdit = null },
            onDismiss = { toEdit = null },
        )
    }
    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete \"${e.title}\"?") },
            confirmButton = { TextButton(onClick = { vm.deleteEntry(e); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun WeekCard(totals: List<DayTotal>, targetKcal: Int?, today: Long) {
    SectionCard("Last 7 days") {
        val days = (6 downTo 0).map { today - it }
        val logged = days.mapNotNull { d -> totals.find { it.epochDay == d } }
        if (logged.isEmpty()) {
            Text(
                "Log your meals and your week will show up here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        val max = maxOf(targetKcal ?: 0, logged.maxOf { it.kcal }).toFloat().coerceAtLeast(1f)
        days.forEach { d ->
            val t = totals.find { it.epochDay == d }
            val over = targetKcal != null && (t?.kcal ?: 0) > targetKcal * 1.05f
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (d == today) "Today" else fmtShortDate(d),
                    Modifier.width(64.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProgressBar(
                    (t?.kcal ?: 0) / max,
                    if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    Modifier.weight(1f),
                    height = 10.dp,
                )
                Text(t?.kcal?.toString() ?: "—", Modifier.width(56.dp).padding(start = 10.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
        val avg = logged.map { it.kcal }.average().roundToInt()
        Text(
            "Average on logged days: $avg kcal" + (targetKcal?.let { " · target $it" } ?: ""),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
