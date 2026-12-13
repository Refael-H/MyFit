package com.myfit.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import com.myfit.app.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import com.myfit.app.ui.components.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.myfit.app.ui.components.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myfit.app.R
import com.myfit.app.data.PlanDayFull
import com.myfit.app.data.WorkoutSession
import com.myfit.app.domain.BodyMath
import com.myfit.app.domain.Exercises
import com.myfit.app.domain.Goal
import com.myfit.app.domain.PlanGenerator
import com.myfit.app.ui.AppViewModel
import com.myfit.app.ui.components.EmptyState
import com.myfit.app.ui.components.HealthConnectCard
import com.myfit.app.ui.components.Pill
import com.myfit.app.ui.components.ProgressBar
import com.myfit.app.ui.components.Ring
import com.myfit.app.ui.components.ScreenScaffold
import com.myfit.app.ui.components.SectionCard
import com.myfit.app.ui.components.Stat
import com.myfit.app.ui.dayName
import com.myfit.app.ui.fmt1
import com.myfit.app.ui.fmtTime
import com.myfit.app.ui.theme.Fit
import com.myfit.app.ui.theme.OverlineStyle
import com.myfit.app.health.WatchWorkout
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(vm: AppViewModel, onStartWorkout: (Int) -> Unit, onOpenTab: (String) -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val body by vm.body.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val targets by vm.targets.collectAsStateWithLifecycle()
    val totals by vm.dayTotals.collectAsStateWithLifecycle()
    val watchWorkouts by vm.watchWorkouts.collectAsStateWithLifecycle()

    // Pull fresh watch data every time Today opens.
    LaunchedEffect(Unit) { vm.refreshHealth(silent = true) }

    val today = LocalDate.now()
    val todayDow = today.dayOfWeek.value
    val name = profile?.name.orEmpty()

    ScreenScaffold(
        title = if (name.isBlank()) "MyFit" else "Hi, $name",
        subtitle = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
    ) {
        if (profile != null && name.isBlank()) {
            item {
                EmptyState(
                    "Welcome to MyFit",
                    "Fill in your profile (age, height, weight and goal). Your plan and suggested weights are built from it.",
                    "Set up profile",
                ) { onOpenTab("me") }
            }
        }

        item {
            val todays = plan.find { it.day.dayOfWeek == todayDow }
            val doneToday = sessions.any { it.epochDay == today.toEpochDay() && it.dayOfWeek == todayDow }
            when {
                plan.isEmpty() -> EmptyState(
                    "Plan your week",
                    "Pick the days and times you go to the gym, and you'll get a plan built for you.",
                    "Choose gym days",
                ) { onOpenTab("plan") }
                todays != null -> WorkoutHero(
                    todays, doneToday, profile?.goal,
                    zepp = watchWorkouts.firstOrNull { it.start.atZone(ZoneId.systemDefault()).toLocalDate() == today }
                        .takeIf { !doneToday },
                ) { onStartWorkout(todayDow) }
                else -> RestHero(plan, todayDow)
            }
        }

        if (plan.isNotEmpty()) item { WeekStrip(plan, sessions, today) }

        item {
            val t = totals.find { it.epochDay == today.toEpochDay() }
            FoodSummary(
                eaten = t?.kcal ?: 0,
                protein = t?.proteinG ?: 0f, carbs = t?.carbsG ?: 0f, fat = t?.fatG ?: 0f,
                target = targets?.kcal,
                targetP = targets?.proteinG, targetC = targets?.carbsG, targetF = targets?.fatG,
                onLog = { onOpenTab("food") },
            )
        }

        item {
            val withWeight = body.filter { it.weightKg != null }
            val latest = withWeight.lastOrNull()
            val loggedToday = body.any { it.epochDay == today.toEpochDay() && !it.fromHealthConnect }
            SectionCard(
                "Body",
                action = if (!loggedToday) {
                    { FilledTonalButton(onClick = { onOpenTab("body") }) { Text("Log weight") } }
                } else null,
            ) {
                if (latest == null) {
                    Text("No weigh-ins yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val w = latest.weightKg!!
                    val avg = withWeight.filter { it.epochDay > today.toEpochDay() - 7 }
                        .mapNotNull { it.weightKg }.takeIf { it.isNotEmpty() }?.average()?.toFloat()
                    val fat = body.lastOrNull { it.bodyFatPct != null }?.bodyFatPct
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Weight kg", fmt1(w))
                        Stat("7-day avg", avg?.let { fmt1(it) } ?: "—")
                        profile?.let { p -> Stat("BMI", fmt1(BodyMath.bmi(w, p.heightCm))) }
                        Stat("Body fat", fat?.let { "${fmt1(it)}%" } ?: "—")
                    }
                    profile?.let { p ->
                        val bmi = BodyMath.bmi(w, p.heightCm)
                        Pill(
                            "BMI · ${BodyMath.bmiCategory(bmi)}",
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item { HealthConnectCard(vm) }
    }
}

@Composable
private fun HeroBox(content: @Composable () -> Unit) {
    val c = Fit.colors
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(c.heroStart, c.heroEnd)))
            .padding(22.dp),
    ) { content() }
}

@Composable
private fun WorkoutHero(day: PlanDayFull, doneToday: Boolean, goal: Goal?, zepp: WatchWorkout?, onStart: () -> Unit) {
    val onHero = Fit.colors.onHero
    val minutes = estimateMinutes(day.exercises.map { it.sets to it.restSec }, goal)
    HeroBox {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("TODAY'S WORKOUT", Modifier.weight(1f), style = OverlineStyle, color = onHero.copy(alpha = 0.75f))
                if (doneToday) Pill("Done ✓", onHero.copy(alpha = 0.18f), onHero)
            }
            Text(day.day.title, style = MaterialTheme.typography.headlineSmall, color = onHero)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                day.slot?.let { HeroFact(fmtTime(it.minuteOfDay), "start") }
                HeroFact("${day.exercises.size}", "exercises")
                HeroFact("~$minutes", "min")
            }
            Text(
                day.exercises.joinToString(" · ") { Exercises.find(it.exerciseId)?.name ?: it.exerciseId },
                style = MaterialTheme.typography.bodySmall,
                color = onHero.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (zepp != null) {
                Pill(
                    "Zepp workout found · ${zepp.minutes} min" + (zepp.avgHr?.let { " · $it bpm" } ?: "") + (zepp.kcal?.let { " · $it kcal" } ?: ""),
                    onHero.copy(alpha = 0.18f), onHero,
                )
            }
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = onHero, contentColor = Fit.colors.heroEnd),
            ) {
                Icon(painterResource(R.drawable.ic_bolt), contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        doneToday -> "Train again"
                        zepp != null -> "Log your sets"
                        else -> "Start workout"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun HeroFact(value: String, label: String) {
    val onHero = Fit.colors.onHero
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = onHero)
        Spacer(Modifier.width(4.dp))
        Text(label, Modifier.padding(bottom = 3.dp), style = MaterialTheme.typography.labelMedium, color = onHero.copy(alpha = 0.75f))
    }
}

@Composable
private fun RestHero(plan: List<PlanDayFull>, todayDow: Int) {
    val onHero = Fit.colors.onHero
    val next = (1..7).map { (todayDow - 1 + it) % 7 + 1 }
        .firstNotNullOfOrNull { d -> plan.find { it.day.dayOfWeek == d } }
    HeroBox {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("REST DAY", style = OverlineStyle, color = onHero.copy(alpha = 0.75f))
            Text("Recover and grow", style = MaterialTheme.typography.headlineSmall, color = onHero)
            Text(
                "Muscles grow between sessions. Go for a walk, eat your protein and sleep well.",
                style = MaterialTheme.typography.bodyMedium, color = onHero.copy(alpha = 0.85f),
            )
            if (next != null) {
                Pill(
                    "Next: ${dayName(next.day.dayOfWeek)} ${next.slot?.let { fmtTime(it.minuteOfDay) } ?: ""} · ${next.day.title}",
                    onHero.copy(alpha = 0.18f), onHero,
                )
            }
        }
    }
}

/** Sun–Sat: gym days have a ring, completed days are filled, today is labelled in colour. */
@Composable
private fun WeekStrip(plan: List<PlanDayFull>, sessions: List<WorkoutSession>, today: LocalDate) {
    val weekStart = com.myfit.app.domain.Week.start(today)
    val gymDays = plan.map { it.day.dayOfWeek }.toSet()
    val doneDays = sessions.filter { it.epochDay >= weekStart.toEpochDay() }
        .map { LocalDate.ofEpochDay(it.epochDay).dayOfWeek.value }.toSet()
    val primary = MaterialTheme.colorScheme.primary
    SectionCard("This week", action = {
        Text(
            "${doneDays.size} of ${plan.size} done",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (d in com.myfit.app.domain.Week.DAYS) {
                val isToday = d == today.dayOfWeek.value
                val done = d in doneDays
                val gym = d in gymDays
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        dayName(d).take(1),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isToday) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    )
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (done) primary else Color.Transparent)
                            .then(
                                if (!done && gym) Modifier.border(2.dp, if (isToday) primary else MaterialTheme.colorScheme.outline, CircleShape)
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            done -> Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                            gym -> Icon(
                                painterResource(R.drawable.ic_dumbbell), contentDescription = null, Modifier.size(16.dp),
                                tint = if (isToday) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            else -> Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodSummary(
    eaten: Int, protein: Float, carbs: Float, fat: Float,
    target: Int?, targetP: Int?, targetC: Int?, targetF: Int?,
    onLog: () -> Unit,
) {
    SectionCard("Food today", action = { FilledTonalButton(onClick = onLog) { Text("Log food") } }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            val over = target != null && eaten > target
            Ring(
                fraction = if (target == null || target == 0) 0f else eaten / target.toFloat(),
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(112.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (target == null) "$eaten" else "${kotlin.math.abs(target - eaten)}",
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when {
                            target == null -> "kcal eaten"
                            over -> "kcal over"
                            else -> "kcal left"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniMacro("Protein", protein, targetP, Fit.colors.protein)
                MiniMacro("Carbs", carbs, targetC, Fit.colors.carbs)
                MiniMacro("Fat", fat, targetF, Fit.colors.fat)
            }
        }
        if (target != null) {
            Text(
                "$eaten of $target kcal eaten",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MiniMacro(label: String, value: Float, target: Int?, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            Text(
                "${value.toInt()}" + (target?.let { " / $it g" } ?: " g"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgressBar(if (target == null || target == 0) 0f else value / target, color, height = 6.dp)
    }
}

/** Rough session length: ~45 s per set plus the rest after it, plus changeovers between exercises. */
private fun estimateMinutes(setsAndRest: List<Pair<Int, Int>>, goal: Goal?): Int {
    val between = goal?.let { PlanGenerator.restBetweenExercises(it) } ?: 120
    val seconds = setsAndRest.sumOf { (sets, rest) -> sets * 45 + (sets - 1) * rest } +
        (setsAndRest.size - 1).coerceAtLeast(0) * between
    return (seconds / 60.0).toInt().coerceAtLeast(1)
}
