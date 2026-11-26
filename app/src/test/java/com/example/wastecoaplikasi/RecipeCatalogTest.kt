package com.example.wastecoaplikasi

import com.example.wastecoaplikasi.data.RecipeEntity
import com.example.wastecoaplikasi.data.missingCatalogRecipes
import com.example.wastecoaplikasi.data.recipeInspiration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeCatalogTest {
    @Test
    fun emptyCatalogGetsAllDefaults() {
        val defaults = listOf(recipe("Egg Fried Rice"), recipe("Tomato Soup"))
        assertEquals(defaults, missingCatalogRecipes(defaults, emptyList()))
    }

    @Test
    fun existingTitlesAreMatchedRegardlessOfCaseAndWhitespace() {
        val soup = recipe("Tomato Soup")
        val defaults = listOf(recipe("Egg Fried Rice"), soup, recipe("tomato soup"))
        assertEquals(listOf(soup), missingCatalogRecipes(defaults, listOf("  EGG   Fried Rice ")))
        assertTrue(missingCatalogRecipes(defaults, listOf("Egg Fried Rice", "Tomato Soup")).isEmpty())
    }

    @Test
    fun recipesBeyondVisibleRecommendationsRemainDiscoverable() {
        val visible = recipe("Egg Fried Rice").copy(id = 1)
        val hiddenRecommendation = recipe("Tomato Soup").copy(id = 2)
        val aiRecipe = recipe("Egg Salad").copy(id = 3, isAiGenerated = true)
        val catalog = listOf(aiRecipe, visible, hiddenRecommendation)

        assertEquals(
            listOf(hiddenRecommendation),
            recipeInspiration(catalog, listOf(aiRecipe, visible), emptyList())
        )
        assertEquals(
            listOf(visible, hiddenRecommendation),
            recipeInspiration(catalog, emptyList(), emptyList())
        )
    }

    private fun recipe(title: String) = RecipeEntity(
        title = title,
        category = "Main Course",
        cookingTime = "15 Mins",
        ingredientsRaw = "Eggs (2 pcs)",
        stepsRaw = "Cook the eggs."
    )
}
