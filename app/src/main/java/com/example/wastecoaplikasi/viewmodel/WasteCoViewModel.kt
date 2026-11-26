package com.example.wastecoaplikasi.viewmodel

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.GeminiRecipeService
import com.example.wastecoaplikasi.data.IngredientQuantity
import com.example.wastecoaplikasi.data.RecipeEntity
import com.example.wastecoaplikasi.data.ShoppingItemEntity
import com.example.wastecoaplikasi.data.WasteCoDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class WasteCoViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = WasteCoDatabase.getDatabase(application).wasteCoDao()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            WasteCoDatabase.ensureRecipesPopulated(dao)
        }
    }

    val foodList: StateFlow<List<FoodItemEntity>> = dao.observeAllFood()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shoppingList: StateFlow<List<ShoppingItemEntity>> = dao.observeShoppingList()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalPoints: StateFlow<Int> = dao.observeTotalPoints()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 120)

    val savedCount: StateFlow<Int> = dao.observeSavedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 8)

    val allRecipes: StateFlow<List<RecipeEntity>> = dao.getAllRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var userName by mutableStateOf("Qwerty")
    var isLoggedIn by mutableStateOf(false)
    var userEmail by mutableStateOf("")

    fun updateUserName(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        userName = trimmed
        viewModelScope.launch {
            if (userEmail.isNotBlank()) {
                dao.updateUserNameByEmail(userEmail.trim(), trimmed)
            }
        }
    }

    fun changePassword(
        oldPassword: String,
        newPassword: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            if (oldPassword.isBlank() || newPassword.isBlank()) {
                onResult(false, "Password lama dan baru tidak boleh kosong.")
                return@launch
            }
            if (newPassword.length < 6) {
                onResult(false, "Password baru minimal 6 karakter.")
                return@launch
            }
            if (userEmail.isBlank()) {
                onResult(false, "Email akun tidak ditemukan. Silakan login ulang.")
                return@launch
            }

            val updatedRows = dao.updateUserPasswordByEmail(userEmail.trim(), oldPassword, newPassword)

            if (updatedRows > 0) {
                onResult(true, "Password berhasil diperbarui.")
            } else {
                onResult(false, "Password lama tidak sesuai.")
            }
        }
    }

    var overbuyingExistingItem by mutableStateOf<FoodItemEntity?>(null)
    var pendingShoppingName by mutableStateOf("")
    var pendingShoppingAmount by mutableStateOf(1.0)
    var pendingShoppingUnit by mutableStateOf("pcs")

    var isGeneratingAi by mutableStateOf(false)
    var aiPopupRecipe by mutableStateOf<RecipeEntity?>(null)
    var aiErrorMessage by mutableStateOf<String?>(null)

    fun generateAiRecipes(currentStock: List<FoodItemEntity>) {
        if (isGeneratingAi) return
        viewModelScope.launch {
            isGeneratingAi = true
            aiErrorMessage = null

            val result = GeminiRecipeService.generateRecipeFromStock(currentStock)
            result.onSuccess { newAiRecipe ->
                val insertedId = dao.insertSingleRecipe(newAiRecipe).toInt()
                aiPopupRecipe = newAiRecipe.copy(id = insertedId)
            }.onFailure { error ->
                aiErrorMessage = "Gagal menghasilkan resep AI: ${error.localizedMessage ?: "Periksa koneksi internet & API Key"}"
            }

            isGeneratingAi = false
        }
    }

    fun dismissAiPopup() {
        aiPopupRecipe = null
    }

    val dashboardRecommendedRecipe: StateFlow<Triple<RecipeEntity, Int, Boolean>?> = combine(
        foodList,
        allRecipes
    ) { currentStock, recipes ->
        if (recipes.isEmpty()) {
            null
        } else {
            val urgentItems = currentStock.filter { it.getStatus() != ExpiryStatus.GOOD }

            val scoredRecipes = recipes.map { recipe ->
                val ingredients = recipe.getIngredientsList()

                val urgentMatchCount = ingredients.count { ing ->
                    urgentItems.any { urgent ->
                        ing.contains(urgent.name, ignoreCase = true) ||
                                urgent.name.contains(ing.substringBefore("(").trim(), ignoreCase = true)
                    }
                }

                val totalAvailableInFridge = ingredients.count { ing ->
                    currentStock.any { stock ->
                        ing.contains(stock.name, ignoreCase = true) ||
                                stock.name.contains(ing.substringBefore("(").trim(), ignoreCase = true)
                    }
                }

                Triple(recipe, urgentMatchCount, totalAvailableInFridge)
            }

            if (urgentItems.isNotEmpty()) {
                val bestUrgent = scoredRecipes.maxWithOrNull(
                    compareBy<Triple<RecipeEntity, Int, Int>> { it.second }
                        .thenBy { it.third }
                ) ?: scoredRecipes.first()

                Triple(bestUrgent.first, bestUrgent.third, bestUrgent.second > 0)
            } else {
                val bestGood = scoredRecipes.maxByOrNull { it.third } ?: scoredRecipes.first()
                Triple(bestGood.first, bestGood.third, false)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun addFoodItem(
        name: String,
        amount: Double,
        unit: String,
        category: String,
        expiryMillis: Long,
        photoUri: String? = null
    ) {
        viewModelScope.launch {
            dao.insertFood(
                FoodItemEntity(
                    name = name,
                    amount = amount,
                    unit = unit,
                    category = category,
                    expirationDateMillis = expiryMillis,
                    photoUri = photoUri
                )
            )
        }
    }

    fun mergeFoodItemAmount(
        existingItem: FoodItemEntity,
        addedAmount: Double,
        newExpiryMillis: Long,
        newPhotoUri: String? = null
    ) {
        viewModelScope.launch {
            val currentInDb = dao.getFood(existingItem.id) ?: existingItem
            val updatedItem = currentInDb.copy(
                amount = currentInDb.amount + addedAmount,
                expirationDateMillis = minOf(currentInDb.expirationDateMillis, newExpiryMillis),
                photoUri = newPhotoUri ?: currentInDb.photoUri
            )
            dao.updateFood(updatedItem)
        }
    }

    fun resolveFood(item: FoodItemEntity, isSaved: Boolean) {
        viewModelScope.launch {
            dao.resolveFoodItem(item, isSaved)
        }
    }

    // Helper normalisasi & tambah ke Shopping List tanpa membuat baris duplikat
    private fun normalizeShoppingName(raw: String): String {
        return raw.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    private suspend fun upsertShoppingItemWithoutDuplicate(
        cleanName: String,
        qtyAmount: Double,
        qtyUnit: String,
        checkOverbuying: Boolean
    ) {
        val normTarget = normalizeShoppingName(cleanName)
        if (normTarget.isBlank()) return

        val currentShopping = shoppingList.first()
        val existingShopping = currentShopping.firstOrNull {
            !it.isPurchased && normalizeShoppingName(it.name) == normTarget
        }

        if (existingShopping != null) {
            dao.updateShoppingItem(
                existingShopping.copy(amount = existingShopping.amount + qtyAmount)
            )
            return
        }

        if (checkOverbuying) {
            val existingStock = dao.findExistingStock(cleanName)
            if (existingStock != null) {
                pendingShoppingName = cleanName
                pendingShoppingAmount = qtyAmount
                pendingShoppingUnit = qtyUnit
                overbuyingExistingItem = existingStock
                return
            }
        }

        dao.insertShoppingItem(
            ShoppingItemEntity(
                name = cleanName,
                amount = qtyAmount,
                unit = qtyUnit
            )
        )
    }

    // Masukkan bahan yang dipilih ke Shopping List TANPA masak & TANPA memotong stok kulkas
    fun addSelectedIngredientsToShoppingOnly(selectedIngredients: List<String>) {
        viewModelScope.launch {
            val addedNames = mutableListOf<String>()
            for (rawIngredient in selectedIngredients.distinct()) {
                val parsed = IngredientQuantity.parse(rawIngredient)
                val cleanName = (parsed?.name ?: rawIngredient.substringBefore("(")).trim()
                if (cleanName.isBlank()) continue

                val qtyAmount = parsed?.amount?.takeIf { it > 0.0 } ?: 1.0
                val qtyUnit = parsed?.unit?.takeIf { it.isNotBlank() } ?: "pcs"
                addedNames.add(cleanName)

                upsertShoppingItemWithoutDuplicate(
                    cleanName = cleanName,
                    qtyAmount = qtyAmount,
                    qtyUnit = qtyUnit,
                    checkOverbuying = false
                )
            }

            if (addedNames.isNotEmpty()) {
                Toast.makeText(
                    getApplication(),
                    "Ditambahkan ke list belanjaan (${addedNames.joinToString(", ")}) tanpa mengurangi stok.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun cookRecipeAndDeductStock(recipe: RecipeEntity) {
        viewModelScope.launch {
            val ingredients = recipe.getIngredientsList()
            val used = dao.cookRecipeAndConsumeIngredients(ingredients)
            if (used < ingredients.size) {
                Toast.makeText(
                    getApplication(),
                    "Stok dipotong untuk ${used}/${ingredients.size} bahan. Periksa stok, takaran, dan satuan bahan lainnya.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Cegah duplikat saat memasukkan bahan pilihan ke Shopping List saat Cook
    fun cookRecipeWithSelectedMissingToShopping(
        recipe: RecipeEntity,
        selectedMissingIngredients: List<String>
    ) {
        viewModelScope.launch {
            val ingredients = recipe.getIngredientsList()
            val addedNames = mutableListOf<String>()

            for (rawIngredient in selectedMissingIngredients.distinct()) {
                val parsed = IngredientQuantity.parse(rawIngredient)
                val cleanName = (parsed?.name ?: rawIngredient.substringBefore("(")).trim()
                if (cleanName.isBlank()) continue

                val qtyAmount = parsed?.amount?.takeIf { it > 0.0 } ?: 1.0
                val qtyUnit = parsed?.unit?.takeIf { it.isNotBlank() } ?: "pcs"
                addedNames.add(cleanName)

                upsertShoppingItemWithoutDuplicate(
                    cleanName = cleanName,
                    qtyAmount = qtyAmount,
                    qtyUnit = qtyUnit,
                    checkOverbuying = true
                )
            }

            val used = dao.cookRecipeAndConsumeIngredients(ingredients)
            if (addedNames.isNotEmpty()) {
                Toast.makeText(
                    getApplication(),
                    "Dimasak ($used/${ingredients.size} stok terpakai). Ditambahkan ke list: ${addedNames.joinToString(", ")}.",
                    Toast.LENGTH_LONG
                ).show()
            } else if (used < ingredients.size) {
                Toast.makeText(
                    getApplication(),
                    "Stok dipotong untuk ${used}/${ingredients.size} bahan. Periksa stok, takaran, dan satuan bahan lainnya.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun cookRecipeAndAddMissingToShopping(
        recipe: RecipeEntity,
        currentStock: List<FoodItemEntity> = foodList.value
    ) {
        viewModelScope.launch {
            val ingredients = recipe.getIngredientsList()
            val missingNames = mutableListOf<String>()
            val now = System.currentTimeMillis()

            for (rawIngredient in ingredients) {
                val parsed = IngredientQuantity.parse(rawIngredient)
                val cleanName = (parsed?.name ?: rawIngredient.substringBefore("(")).trim()
                if (cleanName.isBlank()) continue

                val hasActiveStock = currentStock.any { stock ->
                    stock.amount > 0.0 &&
                            stock.expirationDateMillis >= now && (
                            rawIngredient.contains(stock.name, ignoreCase = true) ||
                                    stock.name.contains(cleanName, ignoreCase = true)
                            )
                }

                if (!hasActiveStock) {
                    val qtyAmount = parsed?.amount?.takeIf { it > 0.0 } ?: 1.0
                    val qtyUnit = parsed?.unit?.takeIf { it.isNotBlank() } ?: "pcs"
                    missingNames.add(cleanName)

                    upsertShoppingItemWithoutDuplicate(
                        cleanName = cleanName,
                        qtyAmount = qtyAmount,
                        qtyUnit = qtyUnit,
                        checkOverbuying = true
                    )
                }
            }

            if (missingNames.isNotEmpty()) {
                val uniqueMissing = missingNames.distinct()
                Toast.makeText(
                    getApplication(),
                    "Bahan yang belum ada (${uniqueMissing.joinToString(", ")}) dimasukkan ke list belanjaan.",
                    Toast.LENGTH_LONG
                ).show()
            }

            val used = dao.cookRecipeAndConsumeIngredients(ingredients)
            if (used < ingredients.size && missingNames.isEmpty()) {
                Toast.makeText(
                    getApplication(),
                    "Stok dipotong untuk ${used}/${ingredients.size} bahan. Periksa stok, takaran, dan satuan bahan lainnya.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun attemptAddShoppingItem(name: String, amount: Double, unit: String) {
        viewModelScope.launch {
            val existing = dao.findExistingStock(name.trim())
            if (existing != null) {
                pendingShoppingName = name.trim()
                pendingShoppingAmount = amount
                pendingShoppingUnit = unit
                overbuyingExistingItem = existing
            } else {
                upsertShoppingItemWithoutDuplicate(
                    cleanName = name.trim(),
                    qtyAmount = amount,
                    qtyUnit = unit,
                    checkOverbuying = false
                )
            }
        }
    }

    fun confirmBuyAnyway() {
        viewModelScope.launch {
            upsertShoppingItemWithoutDuplicate(
                cleanName = pendingShoppingName,
                qtyAmount = pendingShoppingAmount,
                qtyUnit = pendingShoppingUnit,
                checkOverbuying = false
            )
            overbuyingExistingItem = null
        }
    }

    fun dismissOverbuyingModal() {
        overbuyingExistingItem = null
    }

    fun setShoppingPurchased(item: ShoppingItemEntity, purchased: Boolean) {
        viewModelScope.launch {
            if (!dao.setPurchaseAndSyncToFridge(item.id, purchased)) {
                val message = if (purchased) "Jumlah pembelian harus lebih dari nol."
                else "Pembelian lama atau stok yang sudah digunakan tidak bisa dibatalkan."
                Toast.makeText(getApplication(), message, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun deleteShoppingItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            dao.deleteShoppingItem(item)
        }
    }
}