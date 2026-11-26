package com.example.wastecoaplikasi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.RecipeEntity

// Helper hitung jumlah bahan resep yang tersedia di stok aktif
private fun countAvailableIngredients(
    recipe: RecipeEntity,
    foodList: List<FoodItemEntity>
): Int {
    val now = System.currentTimeMillis()
    return recipe.getIngredientsList().count { ing ->
        val cleanIngredient = ing.substringBefore("(").trim()
        foodList.any { fridge ->
            fridge.amount > 0.0 &&
                    fridge.expirationDateMillis >= now && (
                    ing.contains(fridge.name, ignoreCase = true) ||
                            fridge.name.contains(cleanIngredient, ignoreCase = true)
                    )
        }
    }
}

// Helper normalisasi judul untuk mendeteksi resep duplikat / sama
private fun RecipeEntity.normalizedTitleKey(): String {
    return title.trim().lowercase().replace(Regex("\\s+"), " ")
}

@Composable
fun RecipeScreen(
    foodList: List<FoodItemEntity>,
    recipes: List<RecipeEntity>,
    isGeneratingAi: Boolean = false,
    aiPopupRecipe: RecipeEntity? = null,
    aiErrorMessage: String? = null,
    onDismissAiPopup: () -> Unit = {},
    onGenerateAi: () -> Unit = {},
    onCookRecipe: (RecipeEntity) -> Unit = {},
    // Callback masak + bahan pilihan & callback Add to List tanpa motong stok
    onCookRecipeWithSelection: (RecipeEntity, List<String>) -> Unit = { recipe, _ ->
        onCookRecipe(recipe)
    },
    onAddSelectedToShoppingOnly: (List<String>) -> Unit = {},
    externalDismissedRecipeIds: List<Int>? = null,
    externalCookedAiRecipeIds: List<Int>? = null,
    onDismissRecipeId: ((Int) -> Unit)? = null,
    onMarkAiRecipeCookedId: ((Int) -> Unit)? = null
) {
    val urgentCount = foodList.count { it.getStatus() != ExpiryStatus.GOOD }
    var selectedRecipe by remember { mutableStateOf<RecipeEntity?>(null) }
    var showSeeMoreRecommended by remember { mutableStateOf(false) }

    var duplicateNotice by remember { mutableStateOf<String?>(null) }
    var prevAiCount by remember { mutableIntStateOf(-1) }

    LaunchedEffect(recipes) {
        val aiRecipes = recipes.filter { it.isAiGenerated }
        val aiKeys = aiRecipes.map { it.normalizedTitleKey() }
        val hasDuplicateTitle = aiKeys.size != aiKeys.toSet().size

        if (prevAiCount != -1 && aiRecipes.size > prevAiCount && hasDuplicateTitle) {
            duplicateNotice = "Similar AI recipe already exists, duplicate hidden."
        } else if (aiRecipes.size < prevAiCount) {
            duplicateNotice = null
        }
        prevAiCount = aiRecipes.size
    }

    val localDismissedIds = remember { mutableStateListOf<Int>() }
    val localCookedAiIds = remember { mutableStateListOf<Int>() }

    val dismissedRecipeIds = externalDismissedRecipeIds ?: localDismissedIds
    val cookedAiRecipeIds = externalCookedAiRecipeIds ?: localCookedAiIds

    fun handleDismissRecipe(recipeId: Int) {
        if (onDismissRecipeId != null) {
            onDismissRecipeId(recipeId)
        } else if (recipeId !in localDismissedIds) {
            localDismissedIds.add(recipeId)
        }
    }

    fun handleMarkAiCooked(recipe: RecipeEntity) {
        if (recipe.isAiGenerated) {
            if (onMarkAiRecipeCookedId != null) {
                onMarkAiRecipeCookedId(recipe.id)
            } else if (recipe.id !in localCookedAiIds) {
                localCookedAiIds.add(recipe.id)
            }
        }
    }

    fun handleResetDismissed() {
        if (onDismissRecipeId == null) {
            localDismissedIds.clear()
        }
    }

    val activeAiRecipes = remember(recipes, cookedAiRecipeIds) {
        recipes
            .filter { it.isAiGenerated && it.id !in cookedAiRecipeIds }
            .distinctBy { it.normalizedTitleKey() }
    }

    val activeAiTitleKeys = remember(activeAiRecipes) {
        activeAiRecipes.map { it.normalizedTitleKey() }.toSet()
    }

    val stockMatchedDbRecipes = remember(recipes, foodList, dismissedRecipeIds, activeAiTitleKeys) {
        recipes
            .filter { !it.isAiGenerated && it.id !in dismissedRecipeIds }
            .distinctBy { it.normalizedTitleKey() }
            .filter { it.normalizedTitleKey() !in activeAiTitleKeys }
            .map { recipe -> recipe to countAvailableIngredients(recipe, foodList) }
            .filter { (_, matchedCount) -> matchedCount > 0 }
            .sortedByDescending { (_, matchedCount) -> matchedCount }
            .map { (recipe, _) -> recipe }
    }

    val recommendedRecipes = remember(activeAiRecipes, stockMatchedDbRecipes) {
        (activeAiRecipes + stockMatchedDbRecipes).distinctBy { it.normalizedTitleKey() }
    }

    val displayedRecommendedRecipes = remember(recommendedRecipes) {
        recommendedRecipes.take(2)
    }

    val inspirationRecipes = remember(recipes, recommendedRecipes, cookedAiRecipeIds) {
        val recommendedKeys = recommendedRecipes.map { it.normalizedTitleKey() }.toSet()
        val recommendedIds = recommendedRecipes.map { it.id }.toSet()

        val nonAiDbRecipes = recipes.filter { !it.isAiGenerated }
        val cookedAiRecipes = recipes.filter { it.isAiGenerated && it.id in cookedAiRecipeIds }

        (nonAiDbRecipes + cookedAiRecipes)
            .filter { it.id !in recommendedIds && it.normalizedTitleKey() !in recommendedKeys }
            .distinctBy { it.normalizedTitleKey() }
    }

    if (showSeeMoreRecommended) {
        SeeMoreRecommendedRecipesScreen(
            foodList = foodList,
            recommendedRecipes = recommendedRecipes,
            onBack = { showSeeMoreRecommended = false },
            onDismissRecipe = { recipeId -> handleDismissRecipe(recipeId) },
            onSelectRecipe = { recipe -> selectedRecipe = recipe }
        )
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(CreamBg)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "Let's Cook!",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SoftSageCard)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Make Recipe based on Your Fridge Stock",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = DarkText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "AI will recommend recipes based on available ingredients, prioritizing those that are nearing their expiration date.",
                            fontSize = 12.sp,
                            color = DarkText
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(AlertRed)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "! $urgentCount Items to Use",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                duplicateNotice = null
                                onGenerateAi()
                            },
                            enabled = !isGeneratingAi,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                            shape = RoundedCornerShape(50)
                        ) {
                            if (isGeneratingAi) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Generating recipe by Gemini AI...",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Create AI Recommendation",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        aiErrorMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = msg,
                                color = AlertRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        duplicateNotice?.let { notice ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = notice,
                                color = DarkText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Recipe Recommendation",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = DarkText
                        )
                        Text("Based on Your Stock", fontSize = 12.sp, color = Color.Gray)
                    }

                    if (recommendedRecipes.size > 2) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showSeeMoreRecommended = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "See More (${recommendedRecipes.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ForestGreen
                            )
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = "See More Recommended Recipes",
                                tint = ForestGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (recommendedRecipes.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "No stock-matched recipe right now. Generate AI or check inspiration below.",
                                fontSize = 12.sp,
                                color = Color.Gray,
                                modifier = Modifier.weight(1f)
                            )
                            if (dismissedRecipeIds.isNotEmpty() && onDismissRecipeId == null) {
                                TextButton(onClick = { handleResetDismissed() }) {
                                    Text("Reset", color = ForestGreen, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            items(
                displayedRecommendedRecipes,
                key = { "rec_${it.normalizedTitleKey()}_${it.id}" }
            ) { recipe ->
                val ingredients = recipe.getIngredientsList()
                val availableCount = countAvailableIngredients(recipe, foodList)

                RecipeRecommendationCard(
                    recipe = recipe,
                    availableCount = availableCount,
                    totalIngredients = ingredients.size,
                    canDismiss = !recipe.isAiGenerated,
                    onDismiss = { handleDismissRecipe(recipe.id) },
                    onClick = { selectedRecipe = recipe }
                )
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Recipe Inspiration",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = DarkText
                )
                Text("Explore more recipe ideas", fontSize = 12.sp, color = Color.Gray)
            }

            items(
                inspirationRecipes,
                key = { "insp_${it.normalizedTitleKey()}_${it.id}" }
            ) { recipe ->
                val ingredients = recipe.getIngredientsList()
                val availableCount = countAvailableIngredients(recipe, foodList)

                RecipeRecommendationCard(
                    recipe = recipe,
                    availableCount = availableCount,
                    totalIngredients = ingredients.size,
                    canDismiss = false,
                    onDismiss = {},
                    onClick = { selectedRecipe = recipe }
                )
            }
        }
    }

    // 1. Pop-up Otomatis Tepat Setelah Gemini AI Selesai Menghasilkan Resep
    aiPopupRecipe?.let { aiRecipe ->
        RecipeDetailPopupDialog(
            recipe = aiRecipe,
            foodList = foodList,
            onDismiss = onDismissAiPopup,
            onAddToShoppingOnly = { selectedMissing ->
                onAddSelectedToShoppingOnly(selectedMissing)
                onDismissAiPopup()
            },
            onCookRecipe = { selectedMissing ->
                handleMarkAiCooked(aiRecipe)
                onCookRecipeWithSelection(aiRecipe, selectedMissing)
                onDismissAiPopup()
            }
        )
    }

    // 2. Pop-up Detail Ketika Pengguna Mengklik Salah Satu Kartu Resep
    selectedRecipe?.let { recipe ->
        RecipeDetailPopupDialog(
            recipe = recipe,
            foodList = foodList,
            onDismiss = { selectedRecipe = null },
            onAddToShoppingOnly = { selectedMissing ->
                onAddSelectedToShoppingOnly(selectedMissing)
                selectedRecipe = null
            },
            onCookRecipe = { selectedMissing ->
                handleMarkAiCooked(recipe)
                onCookRecipeWithSelection(recipe, selectedMissing)
                selectedRecipe = null
            }
        )
    }
}

@Composable
private fun SeeMoreRecommendedRecipesScreen(
    foodList: List<FoodItemEntity>,
    recommendedRecipes: List<RecipeEntity>,
    onBack: () -> Unit,
    onDismissRecipe: (Int) -> Unit,
    onSelectRecipe: (RecipeEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = DarkText
                    )
                }
                Column {
                    Text(
                        text = "Recommended Recipes",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                    Text(
                        text = "${recommendedRecipes.size} recipes matched with your stock",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        items(
            recommendedRecipes,
            key = { "more_rec_${it.normalizedTitleKey()}_${it.id}" }
        ) { recipe ->
            val ingredients = recipe.getIngredientsList()
            val availableCount = countAvailableIngredients(recipe, foodList)

            RecipeRecommendationCard(
                recipe = recipe,
                availableCount = availableCount,
                totalIngredients = ingredients.size,
                canDismiss = !recipe.isAiGenerated,
                onDismiss = { onDismissRecipe(recipe.id) },
                onClick = { onSelectRecipe(recipe) }
            )
        }
    }
}

@Composable
private fun RecipeRecommendationCard(
    recipe: RecipeEntity,
    availableCount: Int,
    totalIngredients: Int,
    canDismiss: Boolean,
    onDismiss: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = recipe.category.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = AmberGold
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (recipe.isAiGenerated) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ForestGreen
                        ) {
                            Text(
                                text = "AI Based",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (canDismiss) {
                        if (recipe.isAiGenerated) {
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss Recipe",
                                tint = Color.Gray,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SoftSageCard),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Restaurant,
                        contentDescription = null,
                        tint = ForestGreen
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        recipe.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = DarkText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = Color.Gray
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(recipe.cookingTime, fontSize = 12.sp, color = Color.Gray)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "$availableCount/$totalIngredients Ingredients",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = ForestGreen
                        )
                    }
                }
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = Color.Gray
                )
            }
        }
    }
}

@Composable
private fun RecipeDetailPopupDialog(
    recipe: RecipeEntity,
    foodList: List<FoodItemEntity>,
    onDismiss: () -> Unit,
    onAddToShoppingOnly: (List<String>) -> Unit,
    onCookRecipe: (List<String>) -> Unit
) {
    val ingredients = recipe.getIngredientsList()
    val steps = recipe.getStepsList()

    val now = System.currentTimeMillis()
    val missingIngredients = remember(ingredients, foodList) {
        ingredients.filter { ing ->
            val cleanName = ing.substringBefore("(").trim()
            foodList.none { fridge ->
                fridge.amount > 0.0 &&
                        fridge.expirationDateMillis >= now && (
                        ing.contains(fridge.name, ignoreCase = true) ||
                                fridge.name.contains(cleanName, ignoreCase = true)
                        )
            }
        }
    }

    val selectedMissingState = remember(recipe.id, missingIngredients) {
        mutableStateMapOf<String, Boolean>().apply {
            missingIngredients.forEach { put(it, false) }
        }
    }

    val checkedMissingIngredients = missingIngredients.filter { selectedMissingState[it] == true }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${recipe.category} • ${recipe.cookingTime}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AmberGold
                    )
                    if (recipe.isAiGenerated) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ForestGreen
                        ) {
                            Text(
                                text = "AI Based",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = recipe.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = DarkText
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (missingIngredients.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CreamBg)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Missing ingredients — add to Shopping List?",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkText
                            )
                            Text(
                                text = "Select items to add to list without cooking, or cook directly.",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            missingIngredients.forEach { ing ->
                                val isChecked = selectedMissingState[ing] == true
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedMissingState[ing] = !isChecked }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedMissingState[ing] = checked
                                        },
                                        modifier = Modifier.size(28.dp),
                                        colors = CheckboxDefaults.colors(checkedColor = ForestGreen)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = ing,
                                        fontSize = 11.sp,
                                        color = DarkText,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Tombol khusus Add to List tanpa motong stok kulkas
                            if (checkedMissingIngredients.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { onAddToShoppingOnly(checkedMissingIngredients) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "Add ${checkedMissingIngredients.size} to List (No Stock Cut)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ForestGreen
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Text(
                    "Ingredients:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = DarkText
                )
                Spacer(modifier = Modifier.height(6.dp))
                ingredients.forEach { ing ->
                    val matchedFood = foodList.find { fridge ->
                        ing.contains(fridge.name, ignoreCase = true) ||
                                fridge.name.contains(ing.substringBefore("(").trim(), ignoreCase = true)
                    }
                    val statusColor = when (matchedFood?.getStatus()) {
                        ExpiryStatus.USE_IMMEDIATELY -> AlertRed
                        ExpiryStatus.EXPIRED_SOON -> AmberGold
                        ExpiryStatus.GOOD -> ForestGreen
                        null -> Color.Gray
                    }
                    val statusLabel = when (matchedFood?.getStatus()) {
                        ExpiryStatus.USE_IMMEDIATELY -> "Urgent"
                        ExpiryStatus.EXPIRED_SOON -> "Expiring Soon"
                        ExpiryStatus.GOOD -> "In Fridge"
                        null -> "Not in stock"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "• $ing",
                            fontSize = 12.sp,
                            color = DarkText,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Cooking Instructions:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = DarkText
                )
                Spacer(modifier = Modifier.height(6.dp))
                steps.forEachIndexed { i, step ->
                    Text(
                        text = "${i + 1}. $step",
                        fontSize = 12.sp,
                        color = DarkText,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCookRecipe(checkedMissingIngredients) },
                colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                shape = RoundedCornerShape(50)
            ) {
                val label = if (checkedMissingIngredients.isNotEmpty()) {
                    "Cook & Add (${checkedMissingIngredients.size})"
                } else if (missingIngredients.isNotEmpty()) {
                    "Cook Only"
                } else {
                    "Cook & Use Stock (+Pts)"
                }
                Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color.Gray)
            }
        }
    )
}