package com.example.wastecoaplikasi.ui

import android.app.DatePickerDialog
import android.widget.Toast
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.wastecoaplikasi.data.convertStockAmount
import com.example.wastecoaplikasi.data.createStockCameraPhoto
import com.example.wastecoaplikasi.data.discardStockCameraPhoto
import com.example.wastecoaplikasi.data.persistStockPhoto
import com.example.wastecoaplikasi.data.readStockPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

// Helper normalisasi nama bahan untuk mendeteksi nama mirip seperti garlic vs garlics
private fun normalizeIngredientName(rawName: String): String {
    val cleaned = rawName.trim().lowercase().replace(Regex("\\s+"), " ")
    if (cleaned.length <= 3) return cleaned
    return when {
        cleaned.endsWith("ies") && cleaned.length > 4 -> cleaned.dropLast(3) + "y"
        cleaned.endsWith("es") && cleaned.length > 4 -> cleaned.dropLast(2)
        cleaned.endsWith("s") && !cleaned.endsWith("ss") -> cleaned.dropLast(1)
        else -> cleaned
    }
}

private fun findSimilarExistingFood(
    candidateName: String,
    existingFoodList: List<FoodItemEntity>
): FoodItemEntity? {
    val normCandidate = normalizeIngredientName(candidateName)
    if (normCandidate.isBlank()) return null

    return existingFoodList.firstOrNull { item ->
        val normExisting = normalizeIngredientName(item.name)
        normExisting == normCandidate ||
                (normCandidate.length >= 4 && normExisting.contains(normCandidate)) ||
                (normExisting.length >= 4 && normCandidate.contains(normExisting))
    }
}

// Helper membaca photoUri menjadi ImageBitmap
@Composable
internal fun rememberStockItemBitmap(photoUri: String?): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, photoUri, context) {
        value = null
        if (photoUri != null) {
            value = withContext(Dispatchers.IO) { readStockPhoto(context, Uri.parse(photoUri))?.asImageBitmap() }
        }
    }
    return bitmap
}

@Composable
fun FridgeStockScreen(
    foodList: List<FoodItemEntity>,
    onNavigateToAdd: () -> Unit,
    onEditItem: (FoodItemEntity) -> Unit,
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
            Text("Fridge Stock", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText)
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
                placeholder = { Text("Search Ingredients") },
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
                    // Ambil bitmap foto dari item.photoUri
                    val photoBitmap = rememberStockItemBitmap(item.photoUri)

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
                                // Tampilkan foto jika ada, jika tidak pakai ikon default
                                if (photoBitmap != null) {
                                    Image(
                                        bitmap = photoBitmap,
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Outlined.Kitchen, contentDescription = null, tint = ForestGreen)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    text = when {
                                        days < 0 -> "Expired ${-days}d ago"
                                        days == 0L -> "Expired: Today"
                                        days == 1L -> "Expired: Tomorrow"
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
                                IconButton(onClick = { onEditItem(item) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit stok", tint = ForestGreen)
                                }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddItemScreen(
    item: FoodItemEntity?,
    onBack: () -> Unit,
    onSaveItem: (String, Double, String, String, Long, String?) -> Unit,
    existingFoodList: List<FoodItemEntity> = emptyList(),
    onMergeExistingItem: (FoodItemEntity, Double, String, Long, String?) -> Unit
) {
    var name by rememberSaveable(item?.id) { mutableStateOf(item?.name.orEmpty()) }
    var amount by rememberSaveable(item?.id) { mutableStateOf(item?.let { formatStockAmount(it.amount) } ?: "1") }
    var unit by rememberSaveable(item?.id) { mutableStateOf(item?.unit ?: "pcs") }
    var expiryMillis by rememberSaveable(item?.id) {
        mutableLongStateOf(item?.expirationDateMillis ?: Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, 3)
        }.timeInMillis)
    }
    var category by rememberSaveable(item?.id) { mutableStateOf(item?.category ?: "Vegetables") }
    var similarExistingItem by remember { mutableStateOf<FoodItemEntity?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val quantity = amount.trim().replace(',', '.').toDoubleOrNull()
    val valid = name.isNotBlank() && unit.isNotBlank() && category.isNotBlank() &&
        quantity != null && quantity.isFinite() && quantity > 0

    var selectedImageUri by rememberSaveable(item?.id) { mutableStateOf<Uri?>(null) }
    var savingPhoto by remember { mutableStateOf(false) }

    // State dialog pilihan sumber foto & URI kamera sementara
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by rememberSaveable(item?.id) { mutableStateOf<Uri?>(null) }

    fun closeEditor() {
        if (savingPhoto) return
        selectedImageUri?.let { discardStockCameraPhoto(context, it) }
        onBack()
    }
    BackHandler { closeEditor() }

    fun selectPhoto(uri: Uri) {
        selectedImageUri?.takeIf { it != uri }?.let { discardStockCameraPhoto(context, it) }
        selectedImageUri = uri
    }

    fun saveItem(matchedItem: FoodItemEntity? = null) {
        val quantityToSave = quantity ?: return
        val newPhoto = selectedImageUri
        if (savingPhoto) return
        savingPhoto = true
        scope.launch {
            try {
                val photoUri = if (newPhoto == null) item?.photoUri else
                    withContext(Dispatchers.IO) { persistStockPhoto(context, newPhoto) }
                if (newPhoto != null && photoUri == null) {
                    Toast.makeText(context, "Foto tidak bisa disimpan. Pilih foto lain.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                if (matchedItem == null) {
                    onSaveItem(name.trim(), quantityToSave, unit.trim(), category.trim(), expiryMillis, photoUri)
                } else {
                    onMergeExistingItem(matchedItem, quantityToSave, unit.trim(), expiryMillis, photoUri)
                }
                newPhoto?.let { discardStockCameraPhoto(context, it) }
                onBack()
            } finally {
                savingPhoto = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectPhoto(uri)
        }
    }

    // Launcher kamera menggunakan TakePicture
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        pendingCameraUri?.let { uri ->
            if (success) selectPhoto(uri) else discardStockCameraPhoto(context, uri)
        }
        pendingCameraUri = null
    }

    val previewBitmap = rememberStockItemBitmap(selectedImageUri?.toString() ?: item?.photoUri)

    // Dialog pilih Galeri atau Kamera
    if (showPhotoSourceDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoSourceDialog = false },
            containerColor = Color.White,
            title = {
                Text("Add Picture", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DarkText)
            },
            text = {
                Text("Choose how you want to add the ingredient photo.", fontSize = 13.sp, color = Color.Gray)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPhotoSourceDialog = false
                        runCatching {
                            val uri = createStockCameraPhoto(context)
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        }.onFailure {
                            pendingCameraUri?.let { discardStockCameraPhoto(context, it) }
                            pendingCameraUri = null
                            Toast.makeText(context, "Kamera tidak dapat dibuka.", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Camera", color = ForestGreen, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPhotoSourceDialog = false
                        try {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "Galeri tidak dapat dibuka.", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Gallery", color = DarkText, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Dialog Opsi 3 — Merge Quantities vs Create New Batch saat nama mirip sudah ada
    val matchedItem = similarExistingItem
    if (matchedItem != null) {
        val expMillis = expiryMillis
        val existingDays = matchedItem.getRemainingDays()
        val existingExpiryText = when {
            existingDays < 0 -> "Expired ${-existingDays}d ago"
            existingDays == 0L -> "Expires today"
            existingDays == 1L -> "Expires tomorrow"
            else -> "Expires in $existingDays days"
        }

        AlertDialog(
            onDismissRequest = {
                similarExistingItem = null
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Similar Item Found",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = DarkText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "You already have \"${matchedItem.name}\" (${formatStockAmount(matchedItem.amount)} ${matchedItem.unit}, $existingExpiryText) in your fridge.",
                        fontSize = 13.sp,
                        color = DarkText
                    )
                    Text(
                        text = "Choose how to add ${formatStockAmount(checkNotNull(quantity))} ${unit.trim()} of \"${name.trim()}\":",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        similarExistingItem = null
                        saveItem(matchedItem)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Merge Quantities", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        similarExistingItem = null
                        saveItem()
                    }
                ) {
                    Text("Create New Batch", color = DarkText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::closeEditor, enabled = !savingPhoto) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text(if (item == null) "Add Item" else "Edit stok", fontSize = 20.sp, fontWeight = FontWeight.Bold) //[cite: 4]
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CreamBg)
                            .border(1.dp, Color.LightGray, RoundedCornerShape(14.dp))
                            .clickable { showPhotoSourceDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Selected Food Picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = "Add Picture",
                                tint = DarkText,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Picture (Optional)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = DarkText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pictures can help you identify food ingredients more easily.",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Item Name", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Ex: Tomatoes, eggs, etc") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Amount", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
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

                Text("Tanggal kedaluwarsa", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                OutlinedButton(onClick = {
                    val date = Calendar.getInstance().apply { timeInMillis = expiryMillis }
                    DatePickerDialog(context, { _, year, month, day ->
                        date.set(year, month, day, 23, 59, 59)
                        date.set(Calendar.MILLISECOND, 999)
                        expiryMillis = date.timeInMillis
                    }, date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH)).show()
                }) {
                    Text(DateFormat.getDateInstance().format(Date(expiryMillis)))
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Category menjadi Dropdown
                val categoryOptions = remember {
                    listOf(
                        "Vegetables",
                        "Fruits",
                        "Dairy & Eggs",
                        "Meat & Poultry",
                        "Seafood",
                        "Grains & Pantry",
                        "Beverages",
                        "Condiments & Sauces",
                        "Leftovers",
                        "Other"
                    )
                }
                var isCategoryExpanded by remember { mutableStateOf(false) }

                Text("Category", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(4.dp))
                ExposedDropdownMenuBox(
                    expanded = isCategoryExpanded,
                    onExpandedChange = { isCategoryExpanded = !isCategoryExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        placeholder = { Text("Choose Category") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = isCategoryExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )

                    ExposedDropdownMenu(
                        expanded = isCategoryExpanded,
                        onDismissRequest = { isCategoryExpanded = false },
                        containerColor = Color.White
                    ) {
                        categoryOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option, fontSize = 14.sp, color = DarkText) },
                                onClick = {
                                    category = option
                                    isCategoryExpanded = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    enabled = valid && !savingPhoto,
                    onClick = {
                        val match = if (item == null) {
                            findSimilarExistingFood(name.trim(), existingFoodList.filter {
                                convertStockAmount(checkNotNull(quantity), unit, it.unit) != null
                            })
                        } else null
                        if (match != null) {
                            similarExistingItem = match
                            return@Button
                        }
                        saveItem()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Save", color = DarkText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}
