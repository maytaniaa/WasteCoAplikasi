package com.example.wastecoaplikasi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.ShoppingItemEntity

@Composable
fun ShoppingScreen(
    foodList: List<FoodItemEntity>,
    shoppingList: List<ShoppingItemEntity>,
    overbuyingItem: FoodItemEntity?,
    pendingAmountText: String,
    onAddShopping: (String, Double, String) -> Unit,
    onTogglePurchased: (ShoppingItemEntity) -> Unit,
    onDeleteShopping: (ShoppingItemEntity) -> Unit,
    onConfirmBuyAnyway: () -> Unit,
    onDismissOverbuying: () -> Unit
) {
    var itemName by remember { mutableStateOf("") }
    var itemAmount by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
            .padding(16.dp)
    ) {
        Text("What To Buy?", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText) //[cite: 4]
        Spacer(modifier = Modifier.height(10.dp))

        StockSummaryRow(
            total = foodList.size,
            expiredSoon = foodList.count { it.getStatus() == ExpiryStatus.EXPIRED_SOON },
            useImmediately = foodList.count { it.getStatus() == ExpiryStatus.USE_IMMEDIATELY },
            good = foodList.count { it.getStatus() == ExpiryStatus.GOOD }
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(shoppingList, key = { it.id }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.isPurchased,
                            onCheckedChange = { onTogglePurchased(item) },
                            colors = CheckboxDefaults.colors(checkedColor = ForestGreen)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (item.isPurchased) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                text = "Qty: ${item.amount.toInt()} ${item.unit}" + if (item.isPurchased) " • Synced to Fridge" else "",
                                fontSize = 12.sp,
                                color = if (item.isPurchased) ForestGreen else Color.Gray
                            )
                        }
                        IconButton(onClick = { onDeleteShopping(item) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = Color.Gray)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom Card "Add List" sesuai Figma[cite: 4]
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = DarkText)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add List", fontWeight = FontWeight.Bold, fontSize = 16.sp) //[cite: 4]
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    placeholder = { Text("Ex: Tomatoes, eggs, etc") }, //[cite: 4]
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = itemAmount,
                    onValueChange = { itemAmount = it },
                    placeholder = { Text("Ex: 1 pcs") }, //[cite: 4]
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (itemName.isNotBlank()) {
                            val parts = itemAmount.trim().split(" ")
                            val qty = parts.getOrNull(0)?.toDoubleOrNull() ?: 1.0
                            val unit = parts.getOrNull(1) ?: "pcs"
                            onAddShopping(itemName, qty, unit)
                            itemName = ""
                            itemAmount = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Add to List", color = Color.White, fontWeight = FontWeight.SemiBold) //[cite: 4]
                }
            }
        }
    }

    // Modal Peringatan Overbuying ("Stock is Still Available")[cite: 4]
    overbuyingItem?.let { existing ->
        Dialog(onDismissRequest = onDismissOverbuying) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SoftPinkModal)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stock is Still Available", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.Black) //[cite: 4]
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color.Black)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "You still have ${existing.amount.toInt()} ${existing.unit} ${existing.name} at home. Are you sure you want to buy another $pendingAmountText?", //[cite: 4]
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onDismissOverbuying,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Adjust Amount", color = Color.White) //[cite: 4]
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onConfirmBuyAnyway,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CreamBg),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Buy Anyway", color = Color.Black) //[cite: 4]
                    }
                }
            }
        }
    }
}