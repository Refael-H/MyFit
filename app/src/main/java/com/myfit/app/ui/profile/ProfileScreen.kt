package com.myfit.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import com.myfit.app.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.myfit.app.ui.components.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.myfit.app.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myfit.app.ai.AiProvider
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import com.myfit.app.data.BodyEntry
import com.myfit.app.data.Profile
import com.myfit.app.data.ageYears
import com.myfit.app.domain.ActivityLevel
import com.myfit.app.domain.BodyMath
import com.myfit.app.domain.Experience
import com.myfit.app.domain.Goal
import com.myfit.app.domain.Nutrition
import com.myfit.app.domain.Sex
import com.myfit.app.ui.AppViewModel
import com.myfit.app.ui.components.HealthConnectCard
import com.myfit.app.ui.components.Pill
import com.myfit.app.ui.components.ScreenScaffold
import com.myfit.app.ui.components.SectionCard
import com.myfit.app.ui.fmt1
import com.myfit.app.ui.parseNum
import com.myfit.app.ui.theme.Fit
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Profile: an overview you read at a glance, with an Edit button per section.
 * Weight lives in the weigh-in log (Progress → Body), so it's only shown here, not typed in twice.
 */
@Composable
fun ProfileScreen(vm: AppViewModel, onOpenBody: () -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val body by vm.body.collectAsStateWithLifecycle()
    val p = profile
    if (p == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    var editPersonal by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf<String?>(null) }
    val latest = body.lastOrNull { it.weightKg != null }

    ScreenScaffold(title = "Profile") {
        item { ProfileHeader(p, latest) }

        item {
            SectionCard("About you", action = { EditButton { editPersonal = true } }) {
                InfoRow("Name", p.name.ifBlank { "Not set" })
                InfoRow("Date of birth", p.birthEpochDay?.let { "${dateText(it)} · ${p.ageYears()} years" } ?: "${p.age} years (add your date of birth)")
                InfoRow("Height", "${fmt1(p.heightCm).removeSuffix(".0")} cm")
                InfoRow("Sex", p.sex.label, last = true)
            }
        }

        item { WeightCard(p, latest, onOpenBody) }

        item {
            SectionCard("Training") {
                ChoiceRow("Goal", p.goal.label) { picker = "goal" }
                ChoiceRow("Experience", p.experience.label) { picker = "experience" }
                ChoiceRow("Daily activity", p.activity.label, last = true) { picker = "activity" }
                Text(
                    "Changing your goal or experience rebuilds the plan's sets, reps and rest times. Your logged history is kept.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { TargetsCard(vm) }
        item { AiCard(vm) }
        item { HealthConnectCard(vm, compact = true) }
        item {
            Text(
                "All your data is stored only on this phone.",
                Modifier.fillMaxWidth().padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (editPersonal) PersonalDialog(p, onDismiss = { editPersonal = false }) {
        vm.saveProfile(it, null)
        editPersonal = false
    }

    when (picker) {
        "goal" -> ChoiceDialog("Training goal", Goal.entries, p.goal, { it.label }, "Your plan will be rebuilt for the new goal. \"Build muscle + lose fat\" trains like Build muscle and eats like Lose fat.",
            onDismiss = { picker = null }) { vm.saveProfile(p.copy(goal = it), null); picker = null }
        "experience" -> ChoiceDialog("Experience", Experience.entries, p.experience, { it.label }, "Beginners get one set fewer on the big lifts.",
            onDismiss = { picker = null }) { vm.saveProfile(p.copy(experience = it), null); picker = null }
        "activity" -> ChoiceDialog("Daily activity outside the gym", ActivityLevel.entries, p.activity, { it.label }, "Used for your calorie target.",
            onDismiss = { picker = null }) { vm.saveProfile(p.copy(activity = it), null); picker = null }
    }
}

private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy")
private fun dateText(epochDay: Long) = LocalDate.ofEpochDay(epochDay).format(dateFormat)

@Composable
private fun EditButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
        Text("  Edit")
    }
}

@Composable
private fun InfoRow(label: String, value: String, last: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
    if (!last) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ChoiceRow(label: String, value: String, last: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Change $label", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (!last) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun <T> ChoiceDialog(
    title: String, options: List<T>, current: T, label: (T) -> String, note: String,
    onDismiss: () -> Unit, onPick: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text(title) },
        text = {
            Column {
                options.forEach { o ->
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                            .selectable(selected = o == current, role = Role.RadioButton) { if (o == current) onDismiss() else onPick(o) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = o == current, onClick = null)
                        Text(label(o), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(note, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PersonalDialog(p: Profile, onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    val initialHeight = fmt1(p.heightCm).removeSuffix(".0")
    var name by rememberSaveable { mutableStateOf(p.name) }
    var birth by rememberSaveable { mutableStateOf(p.birthEpochDay) }
    var height by rememberSaveable { mutableStateOf(initialHeight) }
    var sex by rememberSaveable { mutableStateOf(p.sex) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    val heightN = parseNum(height)?.takeIf { it in 100f..250f }
    val age = birth?.let { p.copy(birthEpochDay = it).ageYears() }
    val ageOk = age == null || age in 10..100

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About you") },
        confirmButton = {
            Button(
                onClick = { onSave(p.copy(name = name.trim(), birthEpochDay = birth, heightCm = heightN ?: p.heightCm, sex = sex)) },
                enabled = heightN != null && ageOk,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(birth?.let { "Born ${dateText(it)} · $age years" } ?: "Set date of birth")
                }
                if (!ageOk) Text("Check the date: age should be between 10 and 100.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    height, { height = it }, label = { Text("Height (cm)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = height.isNotEmpty() && heightN == null, modifier = Modifier.fillMaxWidth(),
                )
                Text("Sex (used for calorie targets and starting weights)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Sex.entries.forEach { s ->
                        FilterChip(
                            selected = sex == s, onClick = { sex = s }, label = { Text(s.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }
        },
    )

    if (pickDate) {
        val fallback = LocalDate.now().minusYears(p.age.toLong()).toEpochDay()
        val state = rememberDatePickerState(initialSelectedDateMillis = (birth ?: fallback) * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { birth = Math.floorDiv(it, 86_400_000L) }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun ProfileHeader(p: Profile, latest: BodyEntry?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                p.name.trim().take(1).uppercase().ifBlank { "?" },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(p.name.ifBlank { "Your profile" }, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(p.goal.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                val w = latest?.weightKg?.let { " · ${fmt1(it)} kg" } ?: ""
                Pill(
                    "${p.ageYears()} y · ${fmt1(p.heightCm).removeSuffix(".0")} cm$w",
                    MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WeightCard(p: Profile, latest: BodyEntry?, onOpenBody: () -> Unit) {
    SectionCard("Body weight") {
        val w = latest?.weightKg
        if (w == null) {
            Text("No weigh-ins yet. Your weight comes from your weigh-ins (or your scale via Health Connect).", style = MaterialTheme.typography.bodyMedium)
        } else {
            val days = LocalDate.now().toEpochDay() - latest.epochDay
            val ago = when (days) { 0L -> "today"; 1L -> "yesterday"; else -> "$days days ago" }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${fmt1(w)} kg", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Last weigh-in $ago${if (latest.fromHealthConnect) " · from your scale" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val bmi = BodyMath.bmi(w, p.heightCm)
                Pill("BMI ${fmt1(bmi)} · ${BodyMath.bmiCategory(bmi)}", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FilledTonalButton(onClick = onOpenBody, modifier = Modifier.fillMaxWidth()) { Text("Log weigh-in") }
    }
}

@Composable
private fun TargetsCard(vm: AppViewModel) {
    val targets by vm.targets.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    SectionCard("Daily food targets") {
        val t = targets
        val p = profile
        if (t == null || p == null) {
            Text(
                "Log a weigh-in to get calorie and protein targets.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetTile("kcal", "${t.kcal}", MaterialTheme.colorScheme.primary, Modifier.weight(1.2f))
                TargetTile("Protein", "${t.proteinG}g", Fit.colors.protein, Modifier.weight(1f))
                TargetTile("Carbs", "${t.carbsG}g", Fit.colors.carbs, Modifier.weight(1f))
                TargetTile("Fat", "${t.fatG}g", Fit.colors.fat, Modifier.weight(1f))
            }
            Text(
                "Maintenance is about ${t.maintenanceKcal} kcal. Goal: ${Nutrition.goalNote(p.goal)}. " +
                    "These are starting points. If your 7-day average weight isn't moving as you want after 2–3 weeks, adjust by 100–200 kcal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TargetTile(label: String, value: String, accent: Color, modifier: Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(width = 18.dp, height = 4.dp).clip(CircleShape).background(accent))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Pick which AI estimates meals. Each provider keeps its own key, so switching is one tap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiCard(vm: AppViewModel) {
    val active by vm.aiProvider.collectAsStateWithLifecycle()
    val keys by vm.aiKeys.collectAsStateWithLifecycle()
    val models by vm.aiModels.collectAsStateWithLifecycle()
    var key by rememberSaveable(active) { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(false) }
    var pickModel by remember { mutableStateOf(false) }
    val saved = keys[active].orEmpty()

    SectionCard("AI for food estimates") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AiProvider.entries.forEach { p ->
                FilterChip(
                    selected = p == active,
                    onClick = { if (p != active) vm.setAiProvider(p) },
                    label = { Text(p.label + if (keys[p].orEmpty().isNotBlank()) " ✓" else "") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
        Text(
            if (saved.isNotBlank()) "Meals are estimated with ${active.label} (${active.company}). Key saved, ending …${saved.takeLast(4)}."
            else "Get a ${active.label} key at ${active.keyUrl}, then paste it here. It's stored only on this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(if (saved.isBlank()) "Paste ${active.label} key (${active.keyHint})" else "Replace ${active.label} key") },
            singleLine = true,
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { vm.setAiKey(active, key); key = "" }, enabled = key.isNotBlank()) { Text("Save key") }
            TextButton(onClick = { show = !show }) { Text(if (show) "Hide" else "Show") }
            if (saved.isNotBlank()) TextButton(onClick = { vm.setAiKey(active, "") }) { Text("Remove") }
        }
        if (saved.isNotBlank()) {
            val model = models[active].orEmpty()
            ChoiceRow("Model", model.ifBlank { "${active.defaultModel} (default)" }, last = true) { pickModel = true }
        }
    }

    if (pickModel) ModelDialog(vm, active, models[active].orEmpty()) { pickModel = false }
}

/** Lists the models the key can use, straight from the provider, so new models appear without an app update. */
@Composable
private fun ModelDialog(vm: AppViewModel, p: AiProvider, current: String, onDismiss: () -> Unit) {
    var list by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(p) {
        try {
            list = vm.listModels(p)
        } catch (e: Exception) {
            error = "Couldn't load the model list. Check the key and your connection."
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("${p.label} model") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                val options = listOf("") + list.orEmpty().filter { it != p.defaultModel }
                options.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.setAiModel(p, m); onDismiss() }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = m == current, onClick = null)
                        Text(if (m.isBlank()) "${p.defaultModel} (recommended)" else m, Modifier.padding(start = 8.dp))
                    }
                }
                when {
                    error != null -> Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    list == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("  Loading models…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
    )
}
