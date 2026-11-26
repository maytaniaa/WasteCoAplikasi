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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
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

@Composable
fun RecipeScreen(
    foodList: List<FoodItemEntity>,
    recipes: List<RecipeEntity>,
    isGeneratingAi: Boolean = false,
    aiPopupRecipe: RecipeEntity? = null,
    aiErrorMessage: String? = null,
    onDismissAiPopup: () -> Unit = {},
    onGenerateAi: () -> Unit = {},
    onCookRecipe: (RecipeEntity) -> Unit = {}
) {
    val urgentCount = foodList.count { it.getStatus() != ExpiryStatus.GOOD }
    var selectedRecipe by remember { mutableStateOf<RecipeEntity?>(null) }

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

            // Banner AI Recommendation sesuai Figma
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
                        onClick = onGenerateAi,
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
                                "Gemini AI sedang meracik resep...",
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
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                "Recipe Recommendation",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = DarkText
            )
            Text("Based on Your Stock", fontSize = 12.sp, color = Color.Gray)
        }

        items(recipes, key = { it.id }) { recipe ->
            val ingredients = recipe.getIngredientsList()
            val availableCount = ingredients.count { ing ->
                foodList.any { fridge ->
                    ing.contains(fridge.name, ignoreCase = true) ||
                            fridge.name.contains(ing.substringBefore("(").trim(), ignoreCase = true)
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedRecipe = recipe },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    // Baris atas kartu: Kategori di kiri, Badge "AI Based" di pojok kanan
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
                                    text = "$availableCount/${ingredients.size} Ingredients",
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
    }

    // 1. Pop-up Otomatis Tepat Setelah Gemini AI Selesai Menghasilkan Resep
    aiPopupRecipe?.let { aiRecipe ->
        RecipeDetailPopupDialog(
            recipe = aiRecipe,
            foodList = foodList,
            onDismiss = onDismissAiPopup,
            onCookRecipe = {
                onCookRecipe(aiRecipe)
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
            onCookRecipe = {
                onCookRecipe(recipe)
                selectedRecipe = null
            }
        )
    }
}

@Composable
private fun RecipeDetailPopupDialog(
    recipe: RecipeEntity,
    foodList: List<FoodItemEntity>,
    onDismiss: () -> Unit,
    onCookRecipe: () -> Unit
) {
    val ingredients = recipe.getIngredientsList()
    val steps = recipe.getStepsList()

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
                onClick = onCookRecipe,
                colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                shape = RoundedCornerShape(50)
            ) {
                Text("Cook & Use Stock (+Pts)", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color.Gray)
            }
        }
    )
}