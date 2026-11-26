package com.example.wastecoaplikasi.data

internal fun activeRecipeStock(stock: List<FoodItemEntity>, now: Long = System.currentTimeMillis()) =
    stock.filter { it.name.isNotBlank() && it.amount.isFinite() && it.amount > 0 && it.expirationDateMillis >= now }
        .sortedBy { it.expirationDateMillis }

internal fun offlineRecipe(catalog: List<RecipeEntity>, activeStock: List<FoodItemEntity>): RecipeEntity? {
    val names = activeStock.map { it.name.trim().lowercase() }.toSet()
    return catalog.filterNot { it.isAiGenerated }.maxByOrNull { recipe ->
        recipe.getIngredientsList().count { ingredient ->
            ingredient.substringBefore("(").trim().lowercase() in names
        }
    }
}

internal fun geminiRecipe(
    title: String,
    category: String,
    cookingTime: String,
    ingredients: List<String>,
    steps: List<String>
): RecipeEntity {
    require(title.isNotBlank() && ingredients.isNotEmpty() && steps.isNotEmpty())
    require((ingredients + steps).all { it.isNotBlank() && '|' !in it })
    return RecipeEntity(
        title = title.trim(),
        category = category.trim().ifEmpty { "AI Special" },
        cookingTime = cookingTime.trim().ifEmpty { "20 Mins" },
        ingredientsRaw = ingredients.joinToString("|") { it.trim() },
        stepsRaw = steps.joinToString("|") { it.trim() },
        isAiGenerated = true
    )
}
