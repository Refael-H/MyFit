package com.myfit.app.ai

import java.util.Locale
import kotlin.math.roundToInt

/**
 * The items of a logged meal, kept as text in its `details`, one per line:
 * "Rice (150 g) · 195 kcal · P 4.0 · C 42.0 · F 0.5 g". Meals logged before 3.5 have no macros on the line.
 */
object MealItems {
    private val LINE = Regex("""(.*) · (\d+) kcal(?: · P ([\d.]+) · C ([\d.]+) · F ([\d.]+) g)?""")

    class Parsed(val items: List<FoodItem>, /** True if the macros per item had to be guessed. */ val guessed: Boolean)

    fun format(items: List<FoodItem>): String = items.joinToString("\n") {
        // One item is one line, whatever the AI or the person typed.
        val label = (it.name + if (it.portion.isBlank()) "" else " (${it.portion})").replace('\n', ' ')
        String.format(Locale.US, "%s · %d kcal · P %.1f · C %.1f · F %.1f g", label, it.kcal, it.proteinG, it.carbsG, it.fatG)
    }

    /**
     * Reads the items back. Old lines without macros get a share of the meal's macros by calories.
     * A meal with no readable items (typed in by hand) becomes one item.
     */
    fun parse(details: String, title: String, kcal: Int, proteinG: Float, carbsG: Float, fatG: Float): Parsed {
        val whole = Parsed(listOf(FoodItem(title, "", kcal, proteinG, carbsG, fatG)), guessed = false)
        val lines = details.lines().filter { it.isNotBlank() }
        val matches = lines.map { LINE.matchEntire(it) ?: return whole }
        if (matches.isEmpty()) return whole
        val sum = matches.sumOf { it.groupValues[2].toInt() }
        val guessed = matches.size > 1 && matches.any { it.groupValues[3].isEmpty() }
        return Parsed(
            matches.map { m ->
                val (label, k, p, c, f) = m.destructured
                val share = if (sum == 0) 1f / matches.size else k.toInt() / sum.toFloat()
                FoodItem(
                    label, "", k.toInt(),
                    p.toFloatOrNull() ?: (proteinG * share), c.toFloatOrNull() ?: (carbsG * share), f.toFloatOrNull() ?: (fatG * share),
                )
            },
            guessed,
        )
    }

    fun scale(item: FoodItem, factor: Float) = item.copy(
        kcal = (item.kcal * factor).roundToInt(),
        proteinG = item.proteinG * factor, carbsG = item.carbsG * factor, fatG = item.fatG * factor,
    )
}
