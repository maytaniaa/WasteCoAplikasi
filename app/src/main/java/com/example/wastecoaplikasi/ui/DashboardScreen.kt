package com.example.wastecoaplikasi.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.RecipeEntity
import com.example.wastecoaplikasi.data.RecipeModel

@Composable
fun DashboardScreen(
    userName: String,
    foodList: List<FoodItemEntity>,
    recommendedTriple: Triple<RecipeEntity, Int, Boolean>?,
    onCookRecipe: (RecipeEntity) -> Unit,
    onNavigateToStock: () -> Unit,
    onNavigateToRecipe: () -> Unit
) {
    val goodCount = foodList.count { it.getStatus() == ExpiryStatus.GOOD }
    val soonCount = foodList.count { it.getStatus() == ExpiryStatus.EXPIRED_SOON }
    val urgentCount = foodList.count { it.getStatus() == ExpiryStatus.USE_IMMEDIATELY }
    val urgentItems = foodList.filter { it.getStatus() == ExpiryStatus.USE_IMMEDIATELY }
    var showRecipeDetail by remember { mutableStateOf(false) }
    val topRecipe = recommendedTriple?.first
    val availableIngredientsCount = recommendedTriple?.second ?: 0
    val isPrioritizingExpiring = recommendedTriple?.third ?: false



    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Hai, $userName!", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText) //[cite: 3]
        Text("Let's reduce food waste!", fontSize = 14.sp, fontStyle = FontStyle.Italic, color = Color.DarkGray) //[cite: 3]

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
                    Text("Expired Status", fontWeight = FontWeight.Bold, fontSize = 16.sp) //[cite: 3]
                    Text("From total ${foodList.size} items", fontSize = 11.sp, color = Color.Gray) //[cite: 3]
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

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showRecipeDetail = true },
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
                        Text(
                            text = topRecipe?.title ?: "Creamy Tomato Chicken",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color.Gray
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = topRecipe?.cookingTime ?: "25 Mins",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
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

        Spacer(modifier = Modifier.height(16.dp))

        // Kartu Preview Recommended Recipe
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigateToRecipe() },
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Recommended Recipe", fontWeight = FontWeight.Bold, fontSize = 15.sp) //[cite: 3]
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
                        )                    }
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                }
            }
        }
    }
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