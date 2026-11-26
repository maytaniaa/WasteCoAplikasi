package com.example.wastecoaplikasi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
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
import com.example.wastecoaplikasi.data.formatStockAmount
import java.util.concurrent.TimeUnit

@Composable
fun FridgeStockScreen(
    foodList: List<FoodItemEntity>,
    onNavigateToAdd: () -> Unit,
    onMarkSaved: (FoodItemEntity) -> Unit,
    onMarkWasted: (FoodItemEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = foodList.filter { it.name.contains(searchQuery, ignoreCase = true) }

    Scaffold(
        containerColor = CreamBg,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToAdd,
                containerColor = ForestGreen,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add Item")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text("Fridge Stock", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText) //[cite: 3]
            Spacer(modifier = Modifier.height(12.dp))

            StockSummaryRow(
                total = foodList.size,
                expiredSoon = foodList.count { it.getStatus() == ExpiryStatus.EXPIRED_SOON },
                useImmediately = foodList.count { it.getStatus() == ExpiryStatus.USE_IMMEDIATELY },
                good = foodList.count { it.getStatus() == ExpiryStatus.GOOD }
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Ingredients") }, //[cite: 3]
                trailingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
                items(filtered, key = { it.id }) { item ->
                    val statusColor = when (item.getStatus()) {
                        ExpiryStatus.USE_IMMEDIATELY -> AlertRed
                        ExpiryStatus.EXPIRED_SOON -> AmberGold
                        ExpiryStatus.GOOD -> SageGreen
                    }
                    val days = item.getRemainingDays()

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CreamBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Kitchen, contentDescription = null, tint = ForestGreen)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    text = when {
                                        days < 0 -> "Expired ${-days}d ago"
                                        days == 0L -> "Expired: Today" //[cite: 3]
                                        days == 1L -> "Expired: Tomorrow" //[cite: 3]
                                        else -> "Expires in $days days"
                                    },
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(statusColor))
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .border(1.dp, Color.LightGray, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${formatStockAmount(item.amount)} ${item.unit}", fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            // CRUD Cerdas: Tandai Terpakai (+15 Poin) atau Terbuang
                            Column {
                                IconButton(onClick = { onMarkSaved(item) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = "Used", tint = ForestGreen)
                                }
                                IconButton(onClick = { onMarkWasted(item) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Wasted", tint = AlertRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddItemScreen(
    onBack: () -> Unit,
    onSaveItem: (String, Double, String, String, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("pcs") }
    var daysUntilExpiry by remember { mutableStateOf("3") }
    var category by remember { mutableStateOf("Vegetables") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text("Add Item", fontSize = 20.sp, fontWeight = FontWeight.Bold) //[cite: 4]
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Item Name", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) //[cite: 4]
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Ex: Tomatoes, eggs, etc") }, //[cite: 4]
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Amount", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) //[cite: 4]
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { amount = it },
                            placeholder = { Text("Ex: 1") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unit", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            placeholder = { Text("pcs / gr / kg") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text("Shelf Life (Days until Expiration)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) //[cite: 4]
                OutlinedTextField(
                    value = daysUntilExpiry,
                    onValueChange = { daysUntilExpiry = it },
                    placeholder = { Text("Ex: 2 (Red), 4 (Orange), 10 (Green)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text("Category", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) //[cite: 4]
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    placeholder = { Text("Choose Category") }, //[cite: 4]
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val days = daysUntilExpiry.toLongOrNull() ?: 3L
                            val expiryMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days) + TimeUnit.HOURS.toMillis(6)
                            onSaveItem(name.trim(), amount.toDoubleOrNull() ?: 1.0, unit.ifBlank { "pcs" }, category, expiryMillis)
                            onBack()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Save", color = DarkText, fontWeight = FontWeight.Bold, fontSize = 16.sp) //[cite: 4]
                }
            }
        }
    }
}