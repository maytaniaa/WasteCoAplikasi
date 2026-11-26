package com.example.wastecoaplikasi.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.RecipeEntity

@Composable
fun DashboardScreen(
    userName: String,
    foodList: List<FoodItemEntity>,
    recommendedTriple: Triple<RecipeEntity, Int, Boolean>?,
    onNavigateToStock: () -> Unit,
    onNavigateToRecipe: () -> Unit,
    // Callback opsional saat tombol Cook diklik dari pop-up
    onCookRecipe: (RecipeEntity) -> Unit = {}
) {
    val goodCount = foodList.count { it.getStatus() == ExpiryStatus.GOOD }
    val soonCount = foodList.count { it.getStatus() == ExpiryStatus.EXPIRED_SOON }
    val urgentCount = foodList.count { it.getStatus() == ExpiryStatus.USE_IMMEDIATELY }
    val topRecipe = recommendedTriple?.first
    val availableIngredientsCount = recommendedTriple?.second ?: 0

    // State untuk menampilkan pop-up detail resep
    var showRecipeDialog by remember { mutableStateOf(false) }

    // Pakai getRemainingDays() asli dari FoodItemEntity
    val urgentItems = foodList
        .filter { it.getStatus() == ExpiryStatus.USE_IMMEDIATELY }
        .sortedBy { it.getRemainingDays() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Hai, $userName!", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText)
        Text("Let's reduce food waste!", fontSize = 14.sp, fontStyle = FontStyle.Italic, color = Color.DarkGray)

        Spacer(modifier = Modifier.height(16.dp))

        StockSummaryRow(
            total = foodList.size,
            expiredSoon = soonCount,
            useImmediately = urgentCount,
            good = goodCount
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Kartu Donut Chart Expired Status
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Expired Status", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("From total ${foodList.size} items", fontSize = 11.sp, color = Color.Gray)
                    Spacer(modifier = Modifier.height(12.dp))
                    LegendRow(SageGreen, "Good", "$goodCount items")
                    LegendRow(AmberGold, "Expired Soon", "$soonCount items")
                    LegendRow(AlertRed, "Use Immediately", "$urgentCount items")
                }

                Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
                    DonutChart(good = goodCount, soon = soonCount, urgent = urgentCount)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${foodList.size}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Items", fontSize = 11.sp, color = Color.Gray)
                    }
                }
            }
        }

        // Tampilkan section bila ada urgentItems
        if (urgentItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            MustBeUsedImmediatelySection(
                items = urgentItems,
                onSeeMoreClick = onNavigateToStock,
                onItemClick = onNavigateToStock
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Kartu Preview Recommended Recipe
        Card(
            modifier = Modifier
                .fillMaxWidth()
                // Klik kartu langsung buka dialog resep bila tersedia
                .clickable {
                    if (topRecipe != null) {
                        showRecipeDialog = true
                    } else {
                        onNavigateToRecipe()
                    }
                },
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Recommended Recipe", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftSageCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Restaurant, contentDescription = null, tint = ForestGreen)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(topRecipe?.title ?: "Creamy Tomato Chicken", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Gray)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(topRecipe?.cookingTime ?: "25 Mins", fontSize = 12.sp, color = Color.Gray)
                        }
                        Text(
                            text = "$availableIngredientsCount Ingredients Available",
                            fontSize = 12.sp,
                            color = ForestGreen,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                }
            }
        }
    }

    // Pop-up detail resep saat kartu Recommended Recipe diklik
    if (showRecipeDialog && topRecipe != null) {
        DashboardRecipeDetailDialog(
            recipe = topRecipe,
            foodList = foodList,
            onDismiss = { showRecipeDialog = false },
            onCookRecipe = {
                onCookRecipe(topRecipe)
                showRecipeDialog = false
            }
        )
    }
}

// Dialog detail resep di Dashboard
@Composable
private fun DashboardRecipeDetailDialog(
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
                    val cleanIngredient = ing.substringBefore("(").trim()
                    val matchedFood = foodList.find { fridge ->
                        ing.contains(fridge.name, ignoreCase = true) ||
                                fridge.name.contains(cleanIngredient, ignoreCase = true)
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

@Composable
private fun LegendRow(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, fontSize = 12.sp, modifier = Modifier.width(105.dp))
        Text(value, fontSize = 11.sp, color = Color.Gray)
    }
}

@Composable
private fun DonutChart(good: Int, soon: Int, urgent: Int) {
    val total = (good + soon + urgent).coerceAtLeast(1).toFloat()
    val goodSweep = (good / total) * 360f
    val soonSweep = (soon / total) * 360f
    val urgentSweep = (urgent / total) * 360f

    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        val stroke = Stroke(width = 32f, cap = StrokeCap.Butt)
        var startAngle = -90f
        drawArc(SageGreen, startAngle, goodSweep, false, style = stroke)
        startAngle += goodSweep
        drawArc(AmberGold, startAngle, soonSweep, false, style = stroke)
        startAngle += soonSweep
        drawArc(AlertRed, startAngle, urgentSweep, false, style = stroke)
    }
}

@Composable
private fun MustBeUsedImmediatelySection(
    items: List<FoodItemEntity>,
    onSeeMoreClick: () -> Unit,
    onItemClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Must be Used Immediately",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = DarkText
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSeeMoreClick() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "See More",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "See More",
                        tint = Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.take(3).forEach { item ->
                    UrgentFoodCard(
                        item = item,
                        onClick = onItemClick,
                        modifier = Modifier.width(96.dp)
                    )
                }
            }
        }
    }
}

// Helper memuat bitmap dari photoUri
@Composable
private fun rememberUrgentItemBitmap(photoUri: String?): ImageBitmap? {
    val context = LocalContext.current
    return remember(photoUri) {
        photoUri?.let { uriString ->
            runCatching {
                val uri = Uri.parse(uriString)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
}

// Tampilkan item.name, item.getRemainingDays(), dan foto jika ada
@Composable
private fun UrgentFoodCard(
    item: FoodItemEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val daysLeft = item.getRemainingDays()
    val badgeText = when {
        daysLeft < 0L -> "Expired"
        daysLeft == 0L -> "Today"
        daysLeft == 1L -> "1 Day"
        else -> "$daysLeft Days"
    }
    // Ambil bitmap foto item
    val photoBitmap = rememberUrgentItemBitmap(item.photoUri)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CreamBg)
            .clickable { onClick() }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Tampilkan foto jika tersedia, jika tidak pakai ikon default
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Restaurant,
                contentDescription = null,
                tint = DarkText,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.name,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = DarkText,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(AlertRed.copy(alpha = 0.85f))
                .padding(horizontal = 10.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badgeText,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}