package com.example.wastecoaplikasi.viewmodel

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.GeminiRecipeService
import com.example.wastecoaplikasi.data.IngredientQuantity
import com.example.wastecoaplikasi.data.RecipeEntity
import com.example.wastecoaplikasi.data.ShoppingItemEntity
import com.example.wastecoaplikasi.data.WasteCoDatabase
import com.example.wastecoaplikasi.data.WasteLogEntity
import com.example.wastecoaplikasi.data.activeRecipeStock
import com.example.wastecoaplikasi.data.convertStockAmount
import com.example.wastecoaplikasi.data.offlineRecipe
import com.example.wastecoaplikasi.data.passwordChangeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class WasteCoViewModel(application: Application) : AndroidViewModel(application) {
    private val database = WasteCoDatabase.getDatabase(application)
    private val dao = database.wasteCoDao()

    val foodList: StateFlow<List<FoodItemEntity>> = dao.observeAllFood()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shoppingList: StateFlow<List<ShoppingItemEntity>> = dao.observeShoppingList()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalPoints: StateFlow<Int> = dao.observeTotalPoints()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 120)

    val savedCount: StateFlow<Int> = dao.observeSavedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 8)

    val cookedRecipeHistory: StateFlow<List<WasteLogEntity>> = dao.observeCookedRecipeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Flow 10 Katalog Resep dari Room Database
    val allRecipes: StateFlow<List<RecipeEntity>> = dao.getAllRecipes()
        .onStart { dao.ensureRecipeCatalog(WasteCoDatabase.defaultRecipes()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var userName by mutableStateOf("Qwerty")
    var isLoggedIn by mutableStateOf(false)
    var userEmail by mutableStateOf("")
    var stockEditorOpen by mutableStateOf(false)
    var stockBeingEdited by mutableStateOf<FoodItemEntity?>(null)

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
        val email = userEmail.trim()
        val current = oldPassword.trim()
        val replacement = newPassword.trim()
        val error = passwordChangeError(current, replacement)
        if (error != null || email.isBlank()) {
            onResult(false, error ?: "Email akun tidak ditemukan. Silakan login ulang.")
            return
        }

        viewModelScope.launch {
            val updatedRows = dao.updateUserPasswordByEmail(email, current, replacement)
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
    private var pendingShoppingPrice: Long? = null

    var isGeneratingAi by mutableStateOf(false)
    var aiPopupRecipe by mutableStateOf<RecipeEntity?>(null)
    var aiErrorMessage by mutableStateOf<String?>(null)

    fun generateAiRecipes(currentStock: List<FoodItemEntity>) {
        if (isGeneratingAi) return
        val stock = activeRecipeStock(currentStock)
        if (stock.isEmpty()) {
            aiErrorMessage = "Tambahkan bahan aktif ke stok untuk membuat rekomendasi."
            return
        }

        isGeneratingAi = true
        aiErrorMessage = null
        aiPopupRecipe = null
        viewModelScope.launch {
            try {
                val result = GeminiRecipeService.generateRecipeFromStock(stock)
                val generated = result.getOrNull()
                if (generated != null) {
                    aiPopupRecipe = generated.copy(id = dao.insertSingleRecipe(generated).toInt())
                } else {
                    val reason = result.exceptionOrNull()?.message ?: "Unknown error"
                    val fallback = offlineRecipe(allRecipes.value, stock)
                    aiPopupRecipe = fallback
                    aiErrorMessage = if (fallback != null) {
                        "Gemini gagal ($reason). Menampilkan resep dari katalog offline."
                    } else {
                        "Gemini gagal ($reason). Coba lagi atau buka katalog resep."
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                aiErrorMessage = "Resep tidak dapat disimpan (${error.message}). Silakan coba lagi."
            } finally {
                isGeneratingAi = false
            }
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
        addedUnit: String,
        newExpiryMillis: Long,
        newPhotoUri: String? = null
    ) {
        viewModelScope.launch {
            val currentInDb = dao.getFood(existingItem.id) ?: return@launch
            val compatibleAmount = convertStockAmount(addedAmount, addedUnit, currentInDb.unit) ?: return@launch
            val updatedItem = currentInDb.copy(
                amount = currentInDb.amount + compatibleAmount,
                expirationDateMillis = minOf(currentInDb.expirationDateMillis, newExpiryMillis),
                photoUri = newPhotoUri ?: currentInDb.photoUri
            )
            dao.updateFood(updatedItem)
        }
    }

    fun editFoodItem(
        item: FoodItemEntity,
        name: String,
        amount: Double,
        unit: String,
        category: String,
        expiry: Long,
        photoUri: String?
    ) {
        viewModelScope.launch {
            if (dao.editFood(item.id, item.amount, name, amount, unit, category, expiry, photoUri) == 0) {
                Toast.makeText(getApplication(), "Stok berubah. Buka ulang item untuk mengedit.", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun updateShoppingPrice(id: Int, price: Long?) {
        viewModelScope.launch { dao.updateShoppingPrice(id, price) }
    }

    fun resolveFood(item: FoodItemEntity, isSaved: Boolean) {
        viewModelScope.launch {
            dao.resolveFoodItem(item, isSaved)
        }
    }

    private fun selectedShoppingItems(ingredients: List<String>): List<ShoppingItemEntity> {
        return ingredients.distinct().mapNotNull { ingredient ->
            val parsed = IngredientQuantity.parse(ingredient)
            val name = (parsed?.name ?: ingredient.substringBefore("(")).trim()
            if (name.isBlank()) return@mapNotNull null
            ShoppingItemEntity(name = name, amount = parsed?.amount ?: 1.0, unit = parsed?.unit ?: "pcs")
        }
    }

    fun addSelectedIngredientsToShoppingOnly(selectedIngredients: List<String>) {
        val items = selectedShoppingItems(selectedIngredients)
        if (items.isEmpty()) return
        viewModelScope.launch {
            database.withTransaction {
                for (item in items) dao.addOrMergeShoppingItem(item)
            }
            Toast.makeText(
                getApplication(),
                "Ditambahkan ke list belanjaan (${items.joinToString(", ") { it.name }}) tanpa mengurangi stok.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun cookRecipeWithSelectedMissingToShopping(
        recipe: RecipeEntity,
        selectedMissingIngredients: List<String>
    ) {
        viewModelScope.launch {
            val ingredients = recipe.getIngredientsList()
            val items = selectedShoppingItems(selectedMissingIngredients)
            val used = database.withTransaction {
                for (item in items) dao.addOrMergeShoppingItem(item)
                dao.cookRecipeAndConsumeIngredients(ingredients)
            }

            if (used > 0) {
                dao.insertWasteLog(
                    WasteLogEntity(
                        itemName = recipe.title,
                        amount = used.toDouble(),
                        unit = "bahan",
                        actionType = "COOKED_RECIPE",
                        pointsEarned = 0
                    )
                )
            }

            if (items.isNotEmpty()) {
                Toast.makeText(
                    getApplication(),
                    "Dimasak ($used/${ingredients.size} stok terpakai). Ditambahkan ke list: ${items.joinToString(", ") { it.name }}.",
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

                    attemptAddShoppingItem(ShoppingItemEntity(name = cleanName, amount = qtyAmount, unit = qtyUnit))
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
            if (used > 0) {
                dao.insertWasteLog(
                    WasteLogEntity(
                        itemName = recipe.title,
                        amount = used.toDouble(),
                        unit = "bahan",
                        actionType = "COOKED_RECIPE",
                        pointsEarned = 0
                    )
                )
            }
            if (used < ingredients.size && missingNames.isEmpty()) {
                Toast.makeText(
                    getApplication(),
                    "Stok dipotong untuk ${used}/${ingredients.size} bahan. Periksa stok, takaran, dan satuan bahan lainnya.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // --- FUNGSI 3: TARGET BELANJA & DETEKSI OVERBUYING ---
    fun attemptAddShoppingItem(name: String, amount: Double, unit: String, price: Long?) {
        viewModelScope.launch {
            attemptAddShoppingItem(ShoppingItemEntity(name = name.trim(), amount = amount, unit = unit, unitPrice = price))
        }
    }

    private suspend fun attemptAddShoppingItem(item: ShoppingItemEntity) {
        val existing = dao.findExistingStock(item.name)
        if (existing == null) {
            dao.addOrMergeShoppingItem(item)
        } else {
            pendingShoppingName = item.name
            pendingShoppingAmount = item.amount
            pendingShoppingUnit = item.unit
            pendingShoppingPrice = item.unitPrice
            overbuyingExistingItem = existing
        }
    }

    fun confirmBuyAnyway() {
        if (overbuyingExistingItem == null) return
        val item = ShoppingItemEntity(
            name = pendingShoppingName,
            amount = pendingShoppingAmount,
            unit = pendingShoppingUnit,
            unitPrice = pendingShoppingPrice
        )
        overbuyingExistingItem = null
        viewModelScope.launch {
            dao.addOrMergeShoppingItem(item)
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