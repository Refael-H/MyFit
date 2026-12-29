package com.myfit.app.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myfit.app.ai.FoodItem
import com.myfit.app.ai.MealItems
import com.myfit.app.data.FoodEntry
import com.myfit.app.ui.fmtKg
import com.myfit.app.ui.parseNum
import kotlin.math.roundToInt

/** An item being edited, as typed. */
private data class ItemText(val name: String, val kcal: String, val p: String, val c: String, val f: String) {
    constructor(i: FoodItem) : this(i.name, i.kcal.toString(), fmtKg(i.proteinG), fmtKg(i.carbsG), fmtKg(i.fatG))

    /** Null while a number can't be read. Empty means 0. */
    fun toItem(): FoodItem? {
        fun num(s: String) = if (s.isBlank()) 0f else parseNum(s)?.takeIf { it in 0f..100_000f }
        return FoodItem(name.ifBlank { "Food" }, "", (num(kcal) ?: return null).roundToInt(), num(p) ?: return null, num(c) ?: return null, num(f) ?: return null)
    }
}

/** Opens a logged meal: remove, change or add items, and the meal's totals follow. */
@Composable
fun EditMealDialog(e: FoodEntry, onSave: (String, List<FoodItem>) -> Unit, onCopy: () -> Unit, onDismiss: () -> Unit) {
    val parsed = remember(e.id) { MealItems.parse(e.details, e.title, e.kcal, e.proteinG, e.carbsG, e.fatG) }
    val rows = remember(e.id) { mutableStateListOf<ItemText>().apply { addAll(parsed.items.map(::ItemText)) } }
    var title by remember(e.id) { mutableStateOf(e.title) }
    // A meal with a single item opens straight on its numbers.
    var open by remember(e.id) { mutableIntStateOf(if (rows.size == 1) 0 else -1) }
    val items = rows.map { it.toItem() }
    val valid = items.isNotEmpty() && items.all { it != null }
    val ok = items.filterNotNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit meal") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Meal name", title, Modifier.fillMaxWidth(), number = false) { title = it }
                if (parsed.guessed) {
                    Text(
                        "This meal was logged before MyFit kept macros per item, so protein, carbs and fat per item are a rough split. The calories are exact as logged.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                rows.forEachIndexed { i, row ->
                    Row(Modifier.fillMaxWidth().clickable { open = if (open == i) -1 else i }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(row.name.ifBlank { "New item" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                "${row.kcal.ifBlank { "0" }} kcal · P ${row.p.ifBlank { "0" }} · C ${row.c.ifBlank { "0" }} · F ${row.f.ifBlank { "0" }} g" +
                                    if (open == i) "" else " · tap to change",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = {
                            rows.removeAt(i)
                            open = if (open == i) -1 else if (open > i) open - 1 else open
                        }) { Icon(Icons.Filled.Close, contentDescription = "Remove ${row.name}") }
                    }
                    if (open == i) {
                        Field("Item", row.name, Modifier.fillMaxWidth(), number = false) { rows[i] = row.copy(name = it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("kcal", row.kcal, Modifier.weight(1f)) { rows[i] = row.copy(kcal = it) }
                            Field("Protein", row.p, Modifier.weight(1f)) { rows[i] = row.copy(p = it) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("Carbs", row.c, Modifier.weight(1f)) { rows[i] = row.copy(c = it) }
                            Field("Fat", row.f, Modifier.weight(1f)) { rows[i] = row.copy(f = it) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Ate half" to 0.5f, "×1.5" to 1.5f, "×2" to 2f).forEach { (label, factor) ->
                                InputChip(
                                    selected = false, enabled = items[i] != null, label = { Text(label) },
                                    onClick = { items[i]?.let { rows[i] = ItemText(MealItems.scale(it, factor)) } },
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                TextButton(onClick = { rows += ItemText("", "", "", "", ""); open = rows.lastIndex }) { Text("+ Add item") }
                Text(
                    when {
                        rows.isEmpty() -> "Nothing left. Use the bin on the food log to delete the whole meal."
                        !valid -> "Check the numbers above."
                        else -> "Total ${ok.sumOf { it.kcal }} kcal · P ${ok.sumOf { it.proteinG.toDouble() }.roundToInt()} · " +
                            "C ${ok.sumOf { it.carbsG.toDouble() }.roundToInt()} · F ${ok.sumOf { it.fatG.toDouble() }.roundToInt()} g"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onCopy) { Text("Copy to today as a new entry") }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(title, ok) }, enabled = valid) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier, number: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, modifier, label = { Text(label) }, singleLine = true, shape = MaterialTheme.shapes.medium,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
    )
}
