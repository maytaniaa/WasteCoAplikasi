package com.example.wastecoaplikasi

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.ShoppingItemEntity
import com.example.wastecoaplikasi.data.UserEntity
import com.example.wastecoaplikasi.data.WasteCoDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class WasteCoRegressionTest {
    private lateinit var db: WasteCoDatabase
    private val dao get() = db.wasteCoDao()

    @Before
    fun openDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, WasteCoDatabase::class.java).build()
    }

    @After
    fun closeDatabase() = db.close()

    @Test
    fun purchaseCanBeUncheckedAndRecheckedWithoutDuplicatingStock() = runBlocking {
        seed("Tomatoes", 3.0, "pcs")
        dao.insertShoppingItem(ShoppingItemEntity(id = 1, name = "Tomatoes", amount = 2.0, unit = "pcs"))
        assertTrue(dao.setPurchaseAndSyncToFridge(1, true))
        assertTrue(dao.setPurchaseAndSyncToFridge(1, true))
        assertEquals(5.0, dao.observeAllFood().first().sumOf { it.amount }, 0.0)

        assertTrue(dao.setPurchaseAndSyncToFridge(1, false))
        assertEquals(3.0, dao.observeAllFood().first().single().amount, 0.0)
        assertTrue(dao.setPurchaseAndSyncToFridge(1, true))
        assertEquals(5.0, dao.observeAllFood().first().sumOf { it.amount }, 0.0)
    }

    @Test
    fun differentPurchaseUnitsStayInSeparateBatches() = runBlocking {
        seed("Chicken Breast", 500.0, "gr")
        dao.insertShoppingItem(ShoppingItemEntity(id = 1, name = "Chicken Breast", amount = 1.0, unit = "kg"))
        assertTrue(dao.setPurchaseAndSyncToFridge(1, true))
        val batches = dao.observeAllFood().first()
        assertEquals(setOf(500.0 to "gr", 1.0 to "kg"), batches.map { it.amount to it.unit }.toSet())
    }

    @Test
    fun editRefusesStaleAmountAndResolutionRecordsSavedVersusWasted() = runBlocking {
        seed("Radish", 2.0, "pcs")
        seed("Lime", 3.0, "pcs")
        val initial = dao.observeAllFood().first().associateBy { it.name }
        val radish = initial.getValue("Radish")
        val lime = initial.getValue("Lime")
        assertEquals(1, dao.editFood(radish.id, 2.0, "Radish", 1.0, "pcs", radish.category, radish.expirationDateMillis, null))
        assertEquals(0, dao.editFood(radish.id, 2.0, "Radish", 9.0, "pcs", radish.category, radish.expirationDateMillis, null))
        assertEquals(1.0, dao.getFood(radish.id)!!.amount, 0.0)
        dao.resolveFoodItem(radish, isSaved = true)
        dao.resolveFoodItem(lime, isSaved = false)
        dao.resolveFoodItem(radish, isSaved = true)
        assertTrue(dao.observeAllFood().first().isEmpty())
        assertEquals(1, dao.observeSavedCount().first())
        assertEquals(15, dao.observeTotalPoints().first())
    }

    @Test
    fun migrationFromSimulatedVersionThreePreservesStockAndShopping() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "audit-migration-${UUID.randomUUID()}"
        try {
            val legacy = Room.databaseBuilder(context, WasteCoDatabase::class.java, name).build()
            try {
                val legacyDao = legacy.wasteCoDao()
                legacyDao.insertFood(FoodItemEntity(
                    name = "Apple", amount = 2.0, unit = "pcs", category = "Test",
                    expirationDateMillis = System.currentTimeMillis() + 86_400_000
                ))
                legacyDao.insertShoppingItem(ShoppingItemEntity(name = "Rice", amount = 0.5, unit = "kg"))
                legacy.openHelper.writableDatabase.apply {
                    execSQL("ALTER TABLE food_items DROP COLUMN shoppingItemId")
                    execSQL("ALTER TABLE food_items DROP COLUMN photoUri")
                    execSQL("ALTER TABLE shopping_items DROP COLUMN unitPrice")
                    version = 3
                }
            } finally {
                legacy.close()
            }
            val migrated = Room.databaseBuilder(context, WasteCoDatabase::class.java, name)
                .addMigrations(WasteCoDatabase.migration3To4, WasteCoDatabase.migration4To5, WasteCoDatabase.migration5To6)
                .build()
            try {
                    val stock = migrated.wasteCoDao().observeAllFood().first().single()
                    val shopping = migrated.wasteCoDao().observeShoppingList().first().single()
                    assertEquals("Apple", stock.name)
                    assertNull(stock.shoppingItemId)
                    assertNull(stock.photoUri)
                    assertEquals("Rice", shopping.name)
                    assertEquals(0.5, shopping.amount, 0.0)
                    assertNull(shopping.unitPrice)
            } finally {
                migrated.close()
                }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun shoppingMergePreservesUnitsPricesAndPurchasedRows() = runBlocking {
        val item = ShoppingItemEntity(name = "Chicken Breast", amount = 1.0, unit = "kg", unitPrice = 20_000)
        dao.insertShoppingItem(item.copy(isPurchased = true))
        dao.addOrMergeShoppingItem(item)
        dao.addOrMergeShoppingItem(item.copy(name = " chicken   breast ", amount = 500.0, unit = "g", unitPrice = null))
        dao.addOrMergeShoppingItem(item.copy(unitPrice = 25_000))
        dao.addOrMergeShoppingItem(item.copy(unit = "pcs", unitPrice = null))

        val entries = dao.observeShoppingList().first()
        assertEquals(4, entries.size)
        assertEquals(1.0, entries.single { it.isPurchased }.amount, 0.0)
        val merged = entries.single { !it.isPurchased && it.unitPrice == 20_000L }
        assertEquals(1.5, merged.amount, 0.0)
        assertEquals("kg", merged.unit)
        assertEquals(1.0, entries.single { it.unitPrice == 25_000L }.amount, 0.0)
        assertEquals(1.0, entries.single { it.unit == "pcs" }.amount, 0.0)
    }

    @Test
    fun cookDeductsMeasuredAmountsAndKeepsIncompatibleStock() = runBlocking {
        seed("Potatoes", 2.0, "kg")
        seed("Chicken Breast", 0.5, "kg")
        seed("Onion", 2.0, "pcs")
        assertEquals(2, dao.cookRecipeAndConsumeIngredients(
            listOf("Potatoes (2 pcs)", "Chicken Breast (300 gr)", "Onion (1/2 pc)", "Salt")
        ))
        val stock = dao.observeAllFood().first().associateBy { it.name }
        assertEquals(2.0, stock.getValue("Potatoes").amount, 0.0)
        assertEquals(0.2, stock.getValue("Chicken Breast").amount, 0.00001)
        assertEquals(1.5, stock.getValue("Onion").amount, 0.0)
        assertEquals(30, dao.observeTotalPoints().first())
    }

    @Test
    fun consumedPurchaseAndLegacyPurchaseCannotBeReaddedByToggling() = runBlocking {
        dao.insertShoppingItem(ShoppingItemEntity(id = 1, name = "Tomatoes", amount = 2.0, unit = "pcs"))
        assertTrue(dao.setPurchaseAndSyncToFridge(1, true))
        assertEquals(1, dao.cookRecipeAndConsumeIngredients(listOf("Tomatoes (1 pc)")))
        assertFalse(dao.setPurchaseAndSyncToFridge(1, false))
        assertTrue(dao.setPurchaseAndSyncToFridge(1, true))
        assertEquals(1.0, dao.observeAllFood().first().single().amount, 0.0)

        dao.insertShoppingItem(ShoppingItemEntity(id = 2, name = "Onion", amount = 1.0, unit = "pcs", isPurchased = true))
        assertFalse(dao.setPurchaseAndSyncToFridge(2, false))
        assertTrue(dao.getShoppingItem(2)?.isPurchased == true)
    }

    @Test
    fun builtInCatalogIsPopulatedAlongsideAiRecipesWithoutDuplicates() = runBlocking {
        val defaults = WasteCoDatabase.defaultRecipes()
        val aiId = dao.insertSingleRecipe(defaults.first().copy(isAiGenerated = true))

        dao.ensureRecipeCatalog(defaults)
        val initial = dao.getAllRecipes().first()
        dao.ensureRecipeCatalog(defaults)
        val repeated = dao.getAllRecipes().first()

        assertEquals(defaults.size, initial.count { !it.isAiGenerated })
        assertEquals(aiId.toInt(), initial.single { it.isAiGenerated }.id)
        assertEquals(initial, repeated)
    }

    @Test
    fun passwordChangeRequiresCurrentPasswordAndPersistsForLogin() = runBlocking {
        val email = "wasteco-test@example.com"
        dao.registerUser(UserEntity(email = email, fullName = "WasteCo Test", password = "old123"))
        assertEquals(0, dao.updateUserPasswordByEmail(email, "wrong1", "new123"))
        assertNotNull(dao.loginUser(email, "old123"))
        assertEquals(1, dao.updateUserPasswordByEmail(email, "old123", "new123"))
        assertNull(dao.loginUser(email, "old123"))
        assertNotNull(dao.loginUser(email, "new123"))
    }

    private suspend fun seed(name: String, amount: Double, unit: String) {
        dao.insertFood(FoodItemEntity(
            name = name,
            amount = amount,
            unit = unit,
            category = "Test",
            expirationDateMillis = System.currentTimeMillis() + 86_400_000
        ))
    }
}
