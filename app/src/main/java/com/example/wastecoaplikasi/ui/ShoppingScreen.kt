package com.example.wastecoaplikasi.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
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
import java.text.NumberFormat
import java.util.Locale

@Composable
fun ShoppingScreen(
    foodList: List<FoodItemEntity>,
    shoppingList: List<ShoppingItemEntity>,
    overbuyingItem: FoodItemEntity?,
    pendingAmountText: String,
    onAddShopping: (String, Double, String, Long?) -> Unit,
    onUpdatePrice: (Int, Long?) -> Unit,
    onTogglePurchased: (ShoppingItemEntity, Boolean) -> Unit,
    onDeleteShopping: (ShoppingItemEntity) -> Unit,
    onConfirmBuyAnyway: () -> Unit,
    onDismissOverbuying: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var isAddFormVisible by remember { mutableStateOf(false) }
    var itemName by remember { mutableStateOf("") }
    var itemAmount by remember { mutableStateOf("") }
    var itemPrice by remember { mutableStateOf("") }
    var lastSubmittedPrice by remember { mutableStateOf("") }
    var priceItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    val rupiah = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")) }
    val planned = shoppingList.filterNot { it.isPurchased }
    val missingPrices = planned.count { it.unitPrice == null }
    val estimate = planned.sumOf { item ->
        item.unitPrice?.takeIf { item.amount.isFinite() && item.amount > 0 }?.let { price -> item.amount.toBigDecimal() * price.toBigDecimal() } ?: java.math.BigDecimal.ZERO
    }
    var lastSubmittedName by remember { mutableStateOf("") }
    var lastSubmittedAmount by remember { mutableStateOf("") }

    val filteredShoppingList = remember(shoppingList, searchQuery) {
        if (searchQuery.isBlank()) shoppingList
        else shoppingList.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text("What To Buy?", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText)
            Spacer(modifier = Modifier.height(10.dp))

            Text("Estimasi belanja: Rp ${rupiah.format(estimate)}", fontWeight = FontWeight.SemiBold)
            if (missingPrices > 0) Text("$missingPrices item belum punya harga", fontSize = 12.sp)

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
                placeholder = { Text("Search Item", fontSize = 14.sp, color = Color.Gray) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear Search")
                        }
                    } else {
                        Icon(Icons.Outlined.Search, contentDescription = "Search", tint = DarkText)
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = ForestGreen,
                    unfocusedBorderColor = ForestGreen.copy(alpha = 0.6f)
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = if (isAddFormVisible) 16.dp else 80.dp)
            ) {
                items(filteredShoppingList, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.isPurchased,
                                onCheckedChange = { onTogglePurchased(item, it) },
                                colors = CheckboxDefaults.colors(checkedColor = ForestGreen)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    textDecoration = if (item.isPurchased) TextDecoration.LineThrough else TextDecoration.None
                                )
                                Text(
                                    text = "Qty: ${formatAmount(item.amount)} ${item.unit}" +
                                            if (item.isPurchased) " • Synced to Fridge" else "",
                                    fontSize = 12.sp,
                                    color = if (item.isPurchased) ForestGreen else Color.Gray
                                )
                            }
                            TextButton(onClick = { priceItem = item }) {
                                Text(item.unitPrice?.let { "Rp ${rupiah.format(it)}/${item.unit}" } ?: "Isi harga")
                            }
                            IconButton(onClick = { onDeleteShopping(item) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = Color.Gray)
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isAddFormVisible) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(6.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = DarkText)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add List", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                            IconButton(
                                onClick = { isAddFormVisible = false },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Form", tint = Color.Gray)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Item Name", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = itemName,
                            onValueChange = { itemName = it },
                            placeholder = { Text("Ex: Tomatoes, eggs, etc") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Amount", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = itemAmount,
                            onValueChange = { itemAmount = it },
                            placeholder = { Text("Ex: 1 pcs or 2 kg") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = itemPrice,
                            onValueChange = { itemPrice = it.filter(Char::isDigit) },
                            label = { Text("Harga per satuan (Rp, opsional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (itemName.isNotBlank()) {
                                    val (qty, unit) = parseAmountAndUnit(itemAmount)
                                    lastSubmittedName = itemName.trim()
                                    lastSubmittedAmount = itemAmount.trim()
                                    lastSubmittedPrice = itemPrice
                                    onAddShopping(itemName.trim(), qty, unit, itemPrice.toLongOrNull())
                                    itemPrice = ""
                                    itemName = ""
                                    itemAmount = ""
                                    isAddFormVisible = false
                                }
                            },
                            enabled = itemName.isNotBlank() && (itemPrice.isBlank() || itemPrice.toLongOrNull() != null),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Add to List", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (!isAddFormVisible) {
            FloatingActionButton(
                onClick = { isAddFormVisible = true },
                containerColor = ForestGreen,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .size(58.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Shopping Item", modifier = Modifier.size(30.dp))
            }
        }
    }

    priceItem?.let { item ->
        var price by remember(item.id) { mutableStateOf(item.unitPrice?.toString().orEmpty()) }
        AlertDialog(
            onDismissRequest = { priceItem = null },
            title = { Text("Harga per ${item.unit}") },
            text = {
                OutlinedTextField(price, { price = it.filter(Char::isDigit) }, label = { Text("Rp") }, singleLine = true)
            },
            confirmButton = {
                TextButton(
                    enabled = price.isBlank() || price.toLongOrNull() != null,
                    onClick = { onUpdatePrice(item.id, price.toLongOrNull()); priceItem = null }
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { priceItem = null }) { Text("Batal") } }
        )
    }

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
                        Text("Stock is Still Available", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color.Black)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "You still have ${formatAmount(existing.amount)} ${existing.unit} ${existing.name} at home. Are you sure you want to buy another $pendingAmountText?",
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = {
                            itemName = lastSubmittedName
                            itemAmount = lastSubmittedAmount
                            itemPrice = lastSubmittedPrice
                            isAddFormVisible = true
                            onDismissOverbuying()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Adjust Amount", color = Color.White)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onConfirmBuyAnyway,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CreamBg),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Buy Anyway", color = Color.Black)
                    }
                }
            }
        }
    }
}

private fun parseAmountAndUnit(rawInput: String): Pair<Double, String> {
    val cleaned = rawInput.trim()
    if (cleaned.isEmpty()) return Pair(1.0, "pcs")

    val regex = Regex("""^(\d+(?:[.,]\d+)?)\s*(.*)$""")
    val match = regex.find(cleaned)
    return if (match != null) {
        val qty = match.groupValues[1].replace(",", ".").toDoubleOrNull() ?: 1.0
        val unit = match.groupValues[2].trim().ifEmpty { "pcs" }
        Pair(qty, unit)
    } else {
        Pair(1.0, "pcs")
    }
}

private fun formatAmount(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}