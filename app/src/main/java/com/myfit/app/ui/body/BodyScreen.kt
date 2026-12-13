package com.myfit.app.ui.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import com.myfit.app.ui.components.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myfit.app.data.BodyEntry
import com.myfit.app.domain.BodyMath
import com.myfit.app.ui.AppViewModel
import com.myfit.app.ui.components.ChartSeries
import com.myfit.app.ui.components.LineChart
import com.myfit.app.ui.components.Pill
import com.myfit.app.ui.components.ScreenScaffold
import com.myfit.app.ui.components.SectionCard
import com.myfit.app.ui.components.Stat
import com.myfit.app.ui.fmt1
import com.myfit.app.ui.fmtDate
import com.myfit.app.ui.fmtShortDate
import com.myfit.app.ui.parseNum
import java.time.LocalDate

/** Body section of the Progress tab: weigh-ins, trend chart and history. */
@Composable
fun BodyScreen(vm: AppViewModel, header: @Composable () -> Unit) {
    val body by vm.body.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val today = LocalDate.now().toEpochDay()

    var yesterday by rememberSaveable { mutableStateOf(false) }
    var weightText by rememberSaveable { mutableStateOf("") }
    var fatText by rememberSaveable { mutableStateOf("") }
    var rangeDays by rememberSaveable { mutableIntStateOf(90) }
    var toDelete by remember { mutableStateOf<BodyEntry?>(null) }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

    ScreenScaffold(title = "Progress", header = header) {
        item {
            val weights = body.filter { it.weightKg != null && (rangeDays == 0 || it.epochDay > today - rangeDays) }
                .map { it.epochDay to it.weightKg!! }
            val avg = BodyMath.movingAverage(weights)
            SectionCard("Weight trend") {
                TrendStats(body, today)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30 to "30 d", 90 to "90 d", 365 to "1 y", 0 to "All").forEach { (d, label) ->
                        FilterChip(selected = rangeDays == d, onClick = { rangeDays = d }, label = { Text(label) }, colors = chipColors)
                    }
                }
                LineChart(
                    series = listOf(
                        ChartSeries(
                            weights.map { Offset(it.first.toFloat(), it.second) },
                            MaterialTheme.colorScheme.outline, showDots = true, width = 1.dp,
                        ),
                        ChartSeries(
                            avg.map { Offset(it.first.toFloat(), it.second) },
                            MaterialTheme.colorScheme.primary, width = 3.dp,
                        ),
                    ),
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    formatX = { fmtShortDate(it.toLong()) },
                )
                Text(
                    "Dots: daily weigh-ins · Line: 7-day average",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard("Log a weigh-in") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !yesterday, onClick = { yesterday = false }, label = { Text("Today") }, colors = chipColors)
                    FilterChip(selected = yesterday, onClick = { yesterday = true }, label = { Text("Yesterday") }, colors = chipColors)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = weightText, onValueChange = { weightText = it },
                        label = { Text("Weight (kg)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = fatText, onValueChange = { fatText = it },
                        label = { Text("Body fat %") }, singleLine = true,
                        supportingText = { Text("Optional") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f),
                    )
                }
                val w = parseNum(weightText)?.takeIf { it in 20f..400f }
                val f = parseNum(fatText)?.takeIf { it in 2f..75f }
                val p = profile
                if (w != null && p != null) {
                    val bmi = BodyMath.bmi(w, p.heightCm)
                    Pill(
                        "BMI ${fmt1(bmi)} · ${BodyMath.bmiCategory(bmi)}",
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = {
                        vm.logBody(if (yesterday) today - 1 else today, w, f)
                        weightText = ""
                        fatText = ""
                    },
                    enabled = w != null || f != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save weigh-in") }
                Text(
                    "Weigh yourself in the morning, after the toilet and before eating. Day-to-day changes are mostly water, so watch the 7-day average.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (body.isNotEmpty()) {
            item {
                SectionCard("History") {
                    body.reversed().take(60).forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                                Text(
                                    e.weightKg?.let { "${fmt1(it)} kg" } ?: e.bodyFatPct?.let { "${fmt1(it)}% fat" } ?: "—",
                                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                                )
                                val parts = listOfNotNull(
                                    fmtDate(e.epochDay),
                                    e.weightKg?.let { w -> profile?.let { "BMI ${fmt1(BodyMath.bmi(w, it.heightCm))}" } },
                                    e.bodyFatPct?.takeIf { e.weightKg != null }?.let { "${fmt1(it)}% fat" },
                                    if (e.fromHealthConnect) "from watch/scale" else null,
                                )
                                Text(
                                    parts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { toDelete = e }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete entry for ${fmtDate(e.epochDay)}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete entry?") },
            text = { Text("Remove the entry for ${fmtDate(e.epochDay)} from MyFit. Health Connect keeps its own copy.") },
            confirmButton = { TextButton(onClick = { vm.deleteBody(e.epochDay); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TrendStats(body: List<BodyEntry>, today: Long) {
    fun avgBetween(from: Long, to: Long): Float? =
        body.filter { it.epochDay in from..to }.mapNotNull { it.weightKg }.takeIf { it.isNotEmpty() }?.average()?.toFloat()

    val now = avgBetween(today - 6, today)
    val weekAgo = avgBetween(today - 13, today - 7)
    val monthAgo = avgBetween(today - 36, today - 30)
    fun change(old: Float?): String =
        if (now == null || old == null) "—" else (if (now - old >= 0) "+" else "") + fmt1(now - old) + " kg"

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Stat("7-day avg", now?.let { "${fmt1(it)} kg" } ?: "—")
        Stat("vs last week", change(weekAgo))
        Stat("vs a month ago", change(monthAgo))
    }
}
