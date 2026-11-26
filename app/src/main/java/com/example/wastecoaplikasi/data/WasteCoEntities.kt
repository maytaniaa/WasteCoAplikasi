package com.example.wastecoaplikasi.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.concurrent.TimeUnit

enum class ExpiryStatus {
    USE_IMMEDIATELY, // Merah (<= 2 hari)
    EXPIRED_SOON,    // Oranye (3 - 5 hari)
    GOOD             // Hijau (> 5 hari)
}

@Entity(tableName = "food_items")
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val amount: Double,
    val unit: String,           // pcs, gr, kg[cite: 3, 4]
    val category: String,       // Sayur, Buah, Protein, Dairy, dll.
    val expirationDateMillis: Long,
    val shoppingItemId: Int? = null,
    val photoUri: String? = null
) {
    fun getRemainingDays(): Long {
        val diff = expirationDateMillis - System.currentTimeMillis()
        return TimeUnit.MILLISECONDS.toDays(diff)
    }

    fun getStatus(): ExpiryStatus {
        val days = getRemainingDays()
        return when {
            days <= 2 -> ExpiryStatus.USE_IMMEDIATELY
            days in 3..5 -> ExpiryStatus.EXPIRED_SOON
            else -> ExpiryStatus.GOOD
        }
    }
}

@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val amount: Double,
    val unit: String,
    val isPurchased: Boolean = false,
    val unitPrice: Long? = null
)

// Tabel Log untuk Gamifikasi C.E.R.M.A.T (Evaluasi Insight & Achievement)[cite: 1]
@Entity(tableName = "waste_logs")
data class WasteLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val itemName: String,
    val amount: Double,
    val unit: String,
    val actionType: String, // "SAVED" (+15 pts) atau "WASTED" (0 pts)
    val pointsEarned: Int,
    val timestamp: Long = System.currentTimeMillis()
)

// Model Resep AI (Fungsi 2)[cite: 1]
data class RecipeModel(
    val id: Int,
    val title: String,
    val cookingTime: String,
    val ingredients: List<String>,
    val steps: List<String>,
    val matchingCount: Int
)

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val email: String,
    val password: String,
    val fullName: String
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val category: String,
    val cookingTime: String,
    val ingredientsRaw: String,
    val stepsRaw: String,
    val isAiGenerated: Boolean = false // <-- Penanda untuk badge "AI Based"
) {
    fun getIngredientsList(): List<String> =
        ingredientsRaw.split("|").map { it.trim() }.filter { it.isNotEmpty() }

    fun getStepsList(): List<String> =
        stepsRaw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}