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
import com.example.wastecoaplikasi.data.convertStockAmount
import com.example.wastecoaplikasi.data.passwordChangeError
import com.example.wastecoaplikasi.data.RecipeEntity
import com.example.wastecoaplikasi.data.ShoppingItemEntity
import com.example.wastecoaplikasi.data.WasteCoDatabase
import com.example.wastecoaplikasi.data.activeRecipeStock
import com.example.wastecoaplikasi.data.offlineRecipe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class WasteCoViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = WasteCoDatabase.getDatabase(application).wasteCoDao()

    val foodList: StateFlow<List<FoodItemEntity>> = dao.observeAllFood()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shoppingList: StateFlow<List<ShoppingItemEntity>> = dao.observeShoppingList()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecipes: StateFlow<List<RecipeEntity>> = dao.getAllRecipes()
        .onStart { dao.ensureRecipeCatalog(WasteCoDatabase.defaultRecipes()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // State Auth & Navigasi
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

    // State Modal Overbuying (Fungsi 3)
    var overbuyingExistingItem by mutableStateOf<FoodItemEntity?>(null)
    var pendingShoppingName by mutableStateOf("")
    var pendingShoppingAmount by mutableStateOf(1.0)
    var pendingShoppingUnit by mutableStateOf("pcs")
    private var pendingShoppingPrice: Long? = null

    // State Resep AI (Tetap dipertahankan jika masih direferensikan)
    // State Gemini AI Recipe Generator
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
                val generated = GeminiRecipeService.generateRecipeFromStock(stock).getOrNull()
                if (generated != null) {
                    aiPopupRecipe = generated.copy(id = dao.insertSingleRecipe(generated).toInt())
                } else {
                    val fallback = offlineRecipe(allRecipes.value, stock)
                    aiPopupRecipe = fallback
                    aiErrorMessage = if (fallback != null) {
                        "Gemini sedang tidak tersedia. Menampilkan resep dari katalog offline."
                    } else {
                        "Gemini sedang tidak tersedia. Coba lagi atau buka katalog resep."
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                aiErrorMessage = "Resep tidak dapat disimpan. Silakan coba lagi."
            } finally {
                isGeneratingAi = false
            }
        }
    }

    fun dismissAiPopup() {
        aiPopupRecipe = null
    }

    // --- REKOMENDASI RESEP DINAMIS UNTUK DASHBOARD ---
    // Mengembalikan Triple(ResepTerpilih, JumlahBahanTersediaDiKulkas, ApakahMemprioritaskanBahanKedaluwarsa)
    val dashboardRecommendedRecipe: StateFlow<Triple<RecipeEntity, Int, Boolean>?> = combine(
        foodList,
        allRecipes
    ) { currentStock, recipes ->
        if (recipes.isEmpty()) {
            null
        } else {
            // Bahan yang mendekati kedaluwarsa (EXPIRED_SOON / USE_IMMEDIATELY)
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
                // PRIORITAS 1: Utamakan resep yang mengolah bahan mau kedaluwarsa, lalu bahan tersedia terbanyak
                val bestUrgent = scoredRecipes.maxWithOrNull(
                    compareBy<Triple<RecipeEntity, Int, Int>> { it.second }
                        .thenBy { it.third }
                ) ?: scoredRecipes.first()

                Triple(bestUrgent.first, bestUrgent.third, bestUrgent.second > 0)
            } else {
                // PRIORITAS 2: Semua bahan masih GOOD -> tetap rekomendasikan resep dengan stok bahan terbanyak
                val bestGood = scoredRecipes.maxByOrNull { it.third } ?: scoredRecipes.first()
                Triple(bestGood.first, bestGood.third, false)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- FUNGSI 1: CRUD STOK KULKAS ---
    // Tambah parameter opsional photoUri agar tersimpan ke FoodItemEntity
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

    // Gabungkan jumlah item baru ke stok yang sudah ada (Opsi 3)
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
                // Utamakan tanggal kedaluwarsa yang lebih cepat agar status urgensi tetap aman
                expirationDateMillis = minOf(currentInDb.expirationDateMillis, newExpiryMillis),
                photoUri = newPhotoUri ?: currentInDb.photoUri
            )
            dao.updateFood(updatedItem)
        }
    }

    fun editFoodItem(item: FoodItemEntity, name: String, amount: Double, unit: String, category: String, expiry: Long, photoUri: String?) {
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

    // --- FUNGSI 2: MASAK RESEP & OTOMATIS POTONG STOK KULKAS ---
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

    // Deteksi bahan yang tidak punya / belum ada di stok saat Cook & masukkan ke Shopping List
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

                    val existing = dao.findExistingStock(cleanName)
                    if (existing != null) {
                        pendingShoppingName = cleanName
                        pendingShoppingAmount = qtyAmount
                        pendingShoppingUnit = qtyUnit
                        pendingShoppingPrice = null
                        overbuyingExistingItem = existing
                    } else {
                        dao.insertShoppingItem(
                            ShoppingItemEntity(
                                name = cleanName,
                                amount = qtyAmount,
                                unit = qtyUnit
                            )
                        )
                    }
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

    // --- FUNGSI 3: TARGET BELANJA & DETEKSI OVERBUYING ---
    fun attemptAddShoppingItem(name: String, amount: Double, unit: String, price: Long?) {
        viewModelScope.launch {
            val existing = dao.findExistingStock(name.trim())
            if (existing != null) {
                pendingShoppingName = name.trim()
                pendingShoppingAmount = amount
                pendingShoppingUnit = unit
                pendingShoppingPrice = price
                overbuyingExistingItem = existing
            } else {
                dao.insertShoppingItem(ShoppingItemEntity(name = name.trim(), amount = amount, unit = unit, unitPrice = price))
            }
        }
    }

    fun confirmBuyAnyway() {
        viewModelScope.launch {
            dao.insertShoppingItem(
                ShoppingItemEntity(
                    name = pendingShoppingName,
                    amount = pendingShoppingAmount,
                    unit = pendingShoppingUnit,
                    unitPrice = pendingShoppingPrice
                )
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
