package com.example.wastecoaplikasi

import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.activeRecipeStock
import com.example.wastecoaplikasi.data.geminiRecipe
import com.example.wastecoaplikasi.data.offlineRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class RecipeRecommendationsTest {
    @Test
    fun expiredAndEmptyStockAreExcludedAndNearestExpiryComesFirst() {
        val soon = item("Bayam", 1.0, 105)
        val fresh = item("Telur", 2.0, 120)
        assertEquals(
            listOf(soon, fresh),
            activeRecipeStock(listOf(fresh, item("Lama", 1.0, 99), item("Habis", 0.0, 150), soon), 100)
        )
    }

    @Test
    fun offlineRecommendationPrefersMatchingBuiltInRecipe() {
        val ingredients = listOf("Telur (2 buah)")
        val ai = geminiRecipe("Omelet AI", "", "", ingredients, listOf("Masak telur."))
        val builtIn = ai.copy(id = 1, title = "Omelet", isAiGenerated = false)
        val other = builtIn.copy(id = 2, title = "Salad", ingredientsRaw = "Apples (1 pc)")
        val result = offlineRecipe(listOf(ai, other, builtIn), listOf(item("telur", 2.0, 105)))
        assertEquals(builtIn, result)
        assertFalse(requireNotNull(result).isAiGenerated)
    }

    @Test
    fun malformedEntriesCannotBeStoredAsRecipes() {
        assertThrows(IllegalArgumentException::class.java) {
            geminiRecipe("Omelet", "", "", emptyList(), listOf("Masak telur."))
        }
        assertThrows(IllegalArgumentException::class.java) {
            geminiRecipe("Omelet", "", "", listOf("Telur (2 buah)"), listOf("Aduk | Sajikan"))
        }
    }

    private fun item(name: String, amount: Double, expiry: Long) = FoodItemEntity(
        name = name, amount = amount, category = "Test", unit = "pcs", expirationDateMillis = expiry
    )
}
