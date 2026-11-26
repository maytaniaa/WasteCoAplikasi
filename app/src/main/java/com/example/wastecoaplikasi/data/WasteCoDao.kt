package com.example.wastecoaplikasi.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

@Dao
interface WasteCoDao {
    // --- READ ---
    @Query("SELECT * FROM food_items ORDER BY expirationDateMillis ASC")
    fun observeAllFood(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM shopping_items ORDER BY isPurchased ASC, id DESC")
    fun observeShoppingList(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT COALESCE(SUM(pointsEarned), 0) FROM waste_logs")
    fun observeTotalPoints(): Flow<Int>

    @Query("SELECT COUNT(*) FROM waste_logs WHERE actionType = 'SAVED'")
    fun observeSavedCount(): Flow<Int>

    // --- CREATE / UPDATE / DELETE ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFood(item: FoodItemEntity)

    @Update
    suspend fun updateFood(item: FoodItemEntity)

    @Delete
    suspend fun deleteFood(item: FoodItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShoppingItem(item: ShoppingItemEntity)

    @Update
    suspend fun updateShoppingItem(item: ShoppingItemEntity)

    @Delete
    suspend fun deleteShoppingItem(item: ShoppingItemEntity)

    @Insert
    suspend fun insertWasteLog(log: WasteLogEntity)

    @Query("SELECT * FROM recipes ORDER BY isAiGenerated DESC, id DESC")
    fun getAllRecipes(): Flow<List<RecipeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSingleRecipe(recipe: RecipeEntity): Long

    // --- VALIDASI ANTI-OVERBUYING (Fungsi 3)[cite: 1, 4] ---
    @Query("SELECT * FROM food_items WHERE LOWER(name) LIKE '%' || LOWER(:itemName) || '%' LIMIT 1")
    suspend fun findExistingStock(itemName: String): FoodItemEntity?

    // --- CRUD CERDAS 1: Tandai Dimasak (Saved) vs Terbuang (Wasted) + Poin Gamifikasi ---
    @Transaction
    suspend fun resolveFoodItem(item: FoodItemEntity, isSaved: Boolean) {
        val points = if (isSaved) 15 else 0
        insertWasteLog(
            WasteLogEntity(
                itemName = item.name,
                amount = item.amount,
                unit = item.unit,
                actionType = if (isSaved) "SAVED" else "WASTED",
                pointsEarned = points
            )
        )
        deleteFood(item)
    }

    // --- CRUD CERDAS 2: Centang Belanja -> Otomatis Masuk ke Stok Kulkas ---
    @Transaction
    suspend fun togglePurchaseAndSyncToFridge(shoppingItem: ShoppingItemEntity) {
        val newStatus = !shoppingItem.isPurchased
        updateShoppingItem(shoppingItem.copy(isPurchased = newStatus))

        if (newStatus) {
            val existing = findExistingStock(shoppingItem.name)
            val defaultExpiry = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(7)
            if (existing != null) {
                updateFood(existing.copy(amount = existing.amount + shoppingItem.amount))
            } else {
                insertFood(
                    FoodItemEntity(
                        name = shoppingItem.name,
                        amount = shoppingItem.amount,
                        unit = shoppingItem.unit,
                        category = "Groceries",
                        expirationDateMillis = defaultExpiry
                    )
                )
            }
        }
    }

    // --- CRUD CERDAS 3: Masak Resep AI -> Kurangi Stok Sesuai Takaran Resep ---
    @Transaction
    suspend fun consumeIngredientPartially(item: FoodItemEntity, usedAmount: Double) {
        val actualUsed = minOf(item.amount, usedAmount)
        val remaining = Math.round((item.amount - actualUsed) * 100.0) / 100.0

        insertWasteLog(
            WasteLogEntity(
                itemName = item.name,
                amount = actualUsed,
                unit = item.unit,
                actionType = "SAVED",
                pointsEarned = 15
            )
        )

        if (remaining > 0.001) {
            updateFood(item.copy(amount = remaining))
        } else {
            deleteFood(item)
        }
    }

    // --- AUTENTIKASI PENGGUNA ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun registerUser(user: UserEntity)

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) AND password = :password LIMIT 1")
    suspend fun loginUser(email: String, password: String): UserEntity?

    // --- KATALOG RESEP MAKANAN ---
    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun getRecipeCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipes(recipes: List<RecipeEntity>)


}