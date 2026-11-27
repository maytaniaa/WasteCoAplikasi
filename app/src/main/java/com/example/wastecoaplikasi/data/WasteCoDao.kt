package com.example.wastecoaplikasi.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

private fun String.normalizedShoppingName() = trim().lowercase().replace(Regex("\\s+"), " ")

@Dao
interface WasteCoDao {
    // --- READ ---
    @Query("SELECT * FROM food_items ORDER BY expirationDateMillis ASC")
    fun observeAllFood(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM shopping_items ORDER BY isPurchased ASC, id DESC")
    fun observeShoppingList(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE isPurchased = 0 ORDER BY id DESC")
    suspend fun getPendingShoppingItems(): List<ShoppingItemEntity>

    @Query("SELECT COALESCE(SUM(pointsEarned), 0) FROM waste_logs")
    fun observeTotalPoints(): Flow<Int>

    @Query("SELECT COUNT(*) FROM waste_logs WHERE actionType = 'SAVED'")
    fun observeSavedCount(): Flow<Int>

    @Query("SELECT * FROM waste_logs WHERE actionType = 'COOKED_RECIPE' ORDER BY timestamp DESC")
    fun observeCookedRecipeHistory(): Flow<List<WasteLogEntity>>

    // --- CREATE / UPDATE / DELETE ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFood(item: FoodItemEntity)

    @Query("SELECT * FROM food_items WHERE id = :id")
    suspend fun getFood(id: Int): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE shoppingItemId = :shoppingItemId LIMIT 1")
    suspend fun getPurchasedBatch(shoppingItemId: Int): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE TRIM(name) = :name COLLATE NOCASE ORDER BY expirationDateMillis, id")
    suspend fun getIngredientBatches(name: String): List<FoodItemEntity>

    @Query("SELECT * FROM shopping_items WHERE id = :id")
    suspend fun getShoppingItem(id: Int): ShoppingItemEntity?

    @Query("""
        UPDATE food_items SET name = :name, amount = :amount, unit = :unit,
            category = :category, expirationDateMillis = :expiry, photoUri = :photoUri
        WHERE id = :id AND amount = :originalAmount
    """)
    suspend fun editFood(id: Int, originalAmount: Double, name: String, amount: Double,
        unit: String, category: String, expiry: Long, photoUri: String?): Int

    @Query("UPDATE shopping_items SET unitPrice = :price WHERE id = :id")
    suspend fun updateShoppingPrice(id: Int, price: Long?)

    @Update
    suspend fun updateFood(item: FoodItemEntity)

    @Delete
    suspend fun deleteFood(item: FoodItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShoppingItem(item: ShoppingItemEntity)

    @Update
    suspend fun updateShoppingItem(item: ShoppingItemEntity)

    @Transaction
    suspend fun addOrMergeShoppingItem(item: ShoppingItemEntity) {
        val normalizedName = item.name.normalizedShoppingName()
        if (normalizedName.isBlank() || !item.amount.isFinite() || item.amount <= 0.0) return

        for (existing in getPendingShoppingItems()) {
            if (existing.name.normalizedShoppingName() != normalizedName) continue
            if (item.unitPrice != null &&
                (item.unitPrice != existing.unitPrice || !item.unit.trim().equals(existing.unit.trim(), ignoreCase = true))
            ) continue
            val addedAmount = convertStockAmount(item.amount, item.unit, existing.unit) ?: continue
            val total = existing.amount + addedAmount
            if (!total.isFinite()) continue
            updateShoppingItem(existing.copy(amount = total))
            return
        }

        insertShoppingItem(item)
    }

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
        val currentItem = getFood(item.id) ?: return
        val points = if (isSaved) 15 else 0
        recordFoodUse(currentItem, currentItem.amount, isSaved, points)
        deleteFood(currentItem)
    }

    suspend fun recordFoodUse(item: FoodItemEntity, amount: Double, isSaved: Boolean, points: Int) {
        insertWasteLog(
            WasteLogEntity(
                itemName = item.name,
                amount = amount,
                unit = item.unit,
                actionType = if (isSaved) "SAVED" else "WASTED",
                pointsEarned = points
            )
        )
    }

    @Transaction
    suspend fun setPurchaseAndSyncToFridge(itemId: Int, purchased: Boolean): Boolean {
        val item = getShoppingItem(itemId) ?: return false
        if (item.isPurchased == purchased) return true

        if (purchased) {
            if (!item.amount.isFinite() || item.amount <= 0.0) return false
            // Keep the purchase separate so its quantity, unit, and expiry remain intact.
            insertFood(
                FoodItemEntity(
                    name = item.name,
                    amount = item.amount,
                    unit = item.unit,
                    category = "Groceries",
                    expirationDateMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(7),
                    shoppingItemId = item.id
                )
            )
        } else {
            // Older purchases and batches already consumed cannot be reversed safely.
            val batch = getPurchasedBatch(item.id) ?: return false
            if (!sameStockAmount(batch.amount, item.amount)) return false
            deleteFood(batch)
        }
        updateShoppingItem(item.copy(isPurchased = purchased))
        return true
    }

    @Transaction
    suspend fun cookRecipeAndConsumeIngredients(ingredients: List<String>): Int {
        var used = 0
        for (text in ingredients) {
            val ingredient = IngredientQuantity.parse(text) ?: continue
            val compatible = getIngredientBatches(ingredient.name).mapNotNull { batch ->
                if (batch.amount <= 0.0 || batch.expirationDateMillis < System.currentTimeMillis()) {
                    return@mapNotNull null
                }
                val amount = convertStockAmount(batch.amount, batch.unit, ingredient.unit)
                    ?: return@mapNotNull null
                batch to amount
            }
            val total = compatible.sumOf { it.second }
            if (total < ingredient.amount && !sameStockAmount(total, ingredient.amount)) continue

            var remaining = ingredient.amount
            for ((batch, available) in compatible) {
                val takeAll = available <= remaining || sameStockAmount(available, remaining)
                val usedAmount = if (takeAll) batch.amount
                    else checkNotNull(convertStockAmount(remaining, ingredient.unit, batch.unit))
                recordFoodUse(batch, usedAmount, isSaved = true, points = if (remaining == ingredient.amount) 15 else 0)
                if (takeAll) deleteFood(batch)
                else updateFood(batch.copy(amount = batch.amount - usedAmount))
                if (!takeAll || sameStockAmount(remaining, available)) break
                remaining -= available
            }
            used++
        }
        return used
    }

    // --- AUTENTIKASI PENGGUNA ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun registerUser(user: UserEntity)

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) AND password = :password LIMIT 1")
    suspend fun loginUser(email: String, password: String): UserEntity?

    @Query("UPDATE users SET password = :newPassword WHERE LOWER(email) = LOWER(:email) AND password = :oldPassword")
    suspend fun updateUserPasswordByEmail(email: String, oldPassword: String, newPassword: String): Int

    @Query("UPDATE users SET fullName = :newName WHERE LOWER(email) = LOWER(:email)")
    suspend fun updateUserNameByEmail(email: String, newName: String)


    // --- KATALOG RESEP MAKANAN ---
    @Query("SELECT title FROM recipes WHERE isAiGenerated = 0")
    suspend fun getBuiltInRecipeTitles(): List<String>

    @Transaction
    suspend fun ensureRecipeCatalog(defaults: List<RecipeEntity>) {
        val missing = missingCatalogRecipes(defaults, getBuiltInRecipeTitles())
        if (missing.isNotEmpty()) insertRecipes(missing)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipes(recipes: List<RecipeEntity>)


}
