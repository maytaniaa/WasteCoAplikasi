package com.example.wastecoaplikasi.data

private fun String.recipeTitleKey(): String = trim().lowercase().replace(Regex("\\s+"), " ")

internal fun RecipeEntity.normalizedTitleKey(): String = title.recipeTitleKey()

internal fun missingCatalogRecipes(
    defaults: List<RecipeEntity>,
    existingBuiltInTitles: List<String>
): List<RecipeEntity> {
    val knownTitles = existingBuiltInTitles.map { it.recipeTitleKey() }.toMutableSet()
    return defaults.filter { knownTitles.add(it.normalizedTitleKey()) }
}

internal fun recipeInspiration(
    catalog: List<RecipeEntity>,
    displayedRecommendations: List<RecipeEntity>,
    cookedAiIds: Collection<Int>
): List<RecipeEntity> {
    val displayedTitles = displayedRecommendations.map { it.normalizedTitleKey() }.toSet()
    return catalog.asSequence()
        .filter { !it.isAiGenerated || it.id in cookedAiIds }
        .filter { it.normalizedTitleKey() !in displayedTitles }
        .sortedBy { it.isAiGenerated }
        .distinctBy { it.normalizedTitleKey() }
        .toList()
}
