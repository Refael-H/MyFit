package com.myfit.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealItemsTest {
    private val chicken = FoodItem("Chicken breast", "2 pieces (300 g)", 495, 93f, 0f, 10.8f)
    private val rice = FoodItem("Rice", "150 g", 195, 4f, 42f, 0.5f)

    @Test
    fun removingTheRiceLeavesExactlyTheChicken() {
        val m = MealItems.parse(MealItems.format(listOf(chicken, rice)), "Chicken and rice", 690, 97f, 42f, 11.3f)
        assertFalse(m.guessed)
        assertEquals(listOf("Chicken breast (2 pieces (300 g))", "Rice (150 g)"), m.items.map { it.name })
        val left = m.items.first()
        assertEquals(495, left.kcal)
        assertEquals(93f, left.proteinG, 0.01f)
        assertEquals(0f, left.carbsG, 0.01f)
        // Saving and opening again changes nothing.
        assertEquals(m.items, MealItems.parse(MealItems.format(m.items), "x", 0, 0f, 0f, 0f).items)
    }

    @Test
    fun mealsLoggedBefore35KeepTheirCaloriesAndTotals() {
        val old = "Chicken breast (300 g) · 495 kcal\nRice (150 g) · 195 kcal"
        val m = MealItems.parse(old, "Chicken and rice", 690, 97f, 42f, 11.3f)
        assertTrue(m.guessed)
        assertEquals(listOf(495, 195), m.items.map { it.kcal })
        assertEquals(97f, m.items.sumOf { it.proteinG.toDouble() }.toFloat(), 0.01f)
    }

    @Test
    fun handTypedMealIsOneItem() {
        val m = MealItems.parse("", "Protein bar", 210, 20f, 22f, 7f)
        assertEquals(listOf(FoodItem("Protein bar", "", 210, 20f, 22f, 7f)), m.items)
        assertFalse(m.guessed)
    }

    @Test
    fun lineBreaksInANameStayOneItem() {
        assertEquals(1, MealItems.format(listOf(rice.copy(name = "Rice\nwhite"))).lines().size)
    }
}
