package com.myfit.app.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myfit.app.data.Profile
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

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val body by vm.body.collectAsStateWithLifecycle()
    val p = profile
    if (p == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        val latestWeight = body.lastOrNull { it.weightKg != null }?.weightKg
        ProfileForm(p, latestWeight, vm)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileForm(initial: Profile, latestWeight: Float?, vm: AppViewModel) {
    val initialHeight = fmt1(initial.heightCm).removeSuffix(".0")
    val initialWeight = latestWeight?.let { fmt1(it) } ?: ""
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var age by rememberSaveable { mutableStateOf(initial.age.toString()) }
    var height by rememberSaveable { mutableStateOf(initialHeight) }
    var weight by rememberSaveable { mutableStateOf(initialWeight) }
    var sex by rememberSaveable { mutableStateOf(initial.sex) }
    var goal by rememberSaveable { mutableStateOf(initial.goal) }
    var experience by rememberSaveable { mutableStateOf(initial.experience) }
    var activity by rememberSaveable { mutableStateOf(initial.activity) }

    val ageN = age.toIntOrNull()?.takeIf { it in 10..100 }
    val heightN = parseNum(height)?.takeIf { it in 100f..250f }
    val weightN = parseNum(weight)?.takeIf { it in 20f..400f }

    // The save bar only appears when something differs from what's stored.
    val dirty = name.trim() != initial.name || age != initial.age.toString() || height != initialHeight ||
        weight != initialWeight || sex != initial.sex || goal != initial.goal ||
        experience != initial.experience || activity != initial.activity
    val valid = ageN != null && heightN != null && (weight.isBlank() || weightN != null)

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )
    val field = MaterialTheme.shapes.medium

    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(title = "Me", bottomPadding = if (dirty) 100.dp else 24.dp) {
            item { ProfileHeader(initial) }

            item {
                SectionCard("Personal data") {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, shape = field, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            age, { age = it.filter(Char::isDigit) }, label = { Text("Age") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = age.isNotEmpty() && ageN == null, shape = field, modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            height, { height = it }, label = { Text("Height cm") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            isError = height.isNotEmpty() && heightN == null, shape = field, modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            weight, { weight = it }, label = { Text("Weight kg") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            isError = weight.isNotEmpty() && weightN == null, shape = field, modifier = Modifier.weight(1f),
                        )
                    }
                    if (heightN != null && weightN != null) {
                        val bmi = BodyMath.bmi(weightN, heightN)
                        Pill(
                            "BMI ${fmt1(bmi)} · ${BodyMath.bmiCategory(bmi)}",
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FieldLabel("Sex (used for starting weight estimates)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Sex.entries.forEach { s ->
                            FilterChip(selected = sex == s, onClick = { sex = s }, label = { Text(s.label) }, colors = chipColors)
                        }
                    }
                }
            }

            item {
                SectionCard("Training") {
                    FieldLabel("Goal")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Goal.entries.forEach { g ->
                            FilterChip(selected = goal == g, onClick = { goal = g }, label = { Text(g.label) }, colors = chipColors)
                        }
                    }
                    FieldLabel("Experience")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Experience.entries.forEach { e ->
                            FilterChip(selected = experience == e, onClick = { experience = e }, label = { Text(e.label) }, colors = chipColors)
                        }
                    }
                    FieldLabel("Daily activity (outside the gym)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActivityLevel.entries.forEach { a ->
                            FilterChip(selected = activity == a, onClick = { activity = a }, label = { Text(a.label) }, colors = chipColors)
                        }
                    }
                    Text(
                        "Changing these rebuilds your plan's sets, reps and rest times. Your logged history is kept.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item { TargetsCard(vm) }
            item { ApiKeyCard(vm) }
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

        AnimatedVisibility(
            visible = dirty,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        name = initial.name; age = initial.age.toString(); height = initialHeight; weight = initialWeight
                        sex = initial.sex; goal = initial.goal; experience = initial.experience; activity = initial.activity
                    },
                    modifier = Modifier.height(52.dp),
                ) { Text("Undo") }
                Button(
                    onClick = {
                        vm.saveProfile(
                            initial.copy(
                                name = name.trim(), age = ageN ?: initial.age, heightCm = heightN ?: initial.heightCm,
                                sex = sex, goal = goal, experience = experience, activity = activity,
                            ),
                            weightN,
                        )
                    },
                    enabled = valid,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("Save changes", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ProfileHeader(p: Profile) {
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
                Pill("${p.age} y · ${fmt1(p.heightCm).removeSuffix(".0")} cm", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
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
                "Save your weight above to get calorie and protein targets.",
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

@Composable
private fun ApiKeyCard(vm: AppViewModel) {
    val saved by vm.apiKey.collectAsStateWithLifecycle()
    var key by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(false) }
    SectionCard("Claude API key", action = {
        if (saved.isNotBlank()) {
            Pill("Saved ·…${saved.takeLast(4)}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }) {
        Text(
            if (saved.isNotBlank()) "Used for food estimates. Paste a new key below to replace it."
            else "Used for food estimates. Create a key at console.anthropic.com → API Keys, then paste it here. It's stored only on this phone. Each meal estimate costs about 1–3 cents.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(if (saved.isBlank()) "Paste API key" else "Replace key") },
            singleLine = true,
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { vm.setApiKey(key); key = "" }, enabled = key.isNotBlank()) { Text("Save key") }
            TextButton(onClick = { show = !show }) { Text(if (show) "Hide" else "Show") }
            if (saved.isNotBlank()) TextButton(onClick = { vm.setApiKey("") }) { Text("Remove") }
        }
    }
}
