package com.example.wastecoaplikasi.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.GeminiRecipeService
import com.example.wastecoaplikasi.data.RecipeEntity
import com.example.wastecoaplikasi.data.RecipeModel
import com.example.wastecoaplikasi.data.ShoppingItemEntity
import com.example.wastecoaplikasi.data.WasteCoDatabase
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class WasteCoViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = WasteCoDatabase.getDatabase(application).wasteCoDao()

    val foodList: StateFlow<List<FoodItemEntity>> = dao.observeAllFood()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shoppingList: StateFlow<List<ShoppingItemEntity>> = dao.observeShoppingList()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalPoints: StateFlow<Int> = dao.observeTotalPoints()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 120)

    val savedCount: StateFlow<Int> = dao.observeSavedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 8)

    // Flow 10 Katalog Resep dari Room Database
    val allRecipes: StateFlow<List<RecipeEntity>> = dao.getAllRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // State Auth & Navigasi
    var userName by mutableStateOf("Qwerty")
    var isLoggedIn by mutableStateOf(false)

    // State Modal Overbuying (Fungsi 3)
    var overbuyingExistingItem by mutableStateOf<FoodItemEntity?>(null)
    var pendingShoppingName by mutableStateOf("")
    var pendingShoppingAmount by mutableStateOf(1.0)
    var pendingShoppingUnit by mutableStateOf("pcs")

    // State Resep AI (Tetap dipertahankan jika masih direferensikan)
    // State Gemini AI Recipe Generator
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
                // 1. Simpan ke Room Database agar muncul di halaman resep dengan badge "AI Based"
                val insertedId = dao.insertSingleRecipe(newAiRecipe).toInt()
                // 2. Munculkan Pop-up resep hasil Gemini AI secara otomatis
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
    fun addFoodItem(name: String, amount: Double, unit: String, category: String, expiryMillis: Long) {
        viewModelScope.launch {
            dao.insertFood(
                FoodItemEntity(
                    name = name,
                    amount = amount,
                    unit = unit,
                    category = category,
                    expirationDateMillis = expiryMillis
                )
            )
        }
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
            val matched = foodList.value.filter { stock ->
                ingredients.any { ing ->
                    ing.contains(stock.name, ignoreCase = true) ||
                            stock.name.contains(ing.substringBefore("(").trim(), ignoreCase = true)
                }
            }
            if (matched.isNotEmpty()) {
                dao.cookRecipeAndConsumeIngredients(matched)
            }
        }
    }

    // Overload lama agar kompatibel jika masih dipanggil dengan RecipeModel
    fun cookRecipeAndDeductStock(recipe: RecipeModel) {
        viewModelScope.launch {
            val matched = foodList.value.filter { stock ->
                recipe.ingredients.any { ing -> stock.name.equals(ing, ignoreCase = true) }
            }
            dao.cookRecipeAndConsumeIngredients(matched)
        }
    }

    // --- FUNGSI 3: TARGET BELANJA & DETEKSI OVERBUYING ---
    fun attemptAddShoppingItem(name: String, amount: Double, unit: String) {
        viewModelScope.launch {
            val existing = dao.findExistingStock(name.trim())
            if (existing != null) {
                pendingShoppingName = name.trim()
                pendingShoppingAmount = amount
                pendingShoppingUnit = unit
                overbuyingExistingItem = existing
            } else {
                dao.insertShoppingItem(ShoppingItemEntity(name = name.trim(), amount = amount, unit = unit))
            }
        }
    }

    fun confirmBuyAnyway() {
        viewModelScope.launch {
            dao.insertShoppingItem(
                ShoppingItemEntity(
                    name = pendingShoppingName,
                    amount = pendingShoppingAmount,
                    unit = pendingShoppingUnit
                )
            )
            overbuyingExistingItem = null
        }
    }

    fun dismissOverbuyingModal() {
        overbuyingExistingItem = null
    }

    fun toggleShoppingPurchased(item: ShoppingItemEntity) {
        viewModelScope.launch {
            dao.togglePurchaseAndSyncToFridge(item)
        }
    }

    fun deleteShoppingItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            dao.deleteShoppingItem(item)
        }
    }
}