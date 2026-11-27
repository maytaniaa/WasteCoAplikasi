package com.example.wastecoaplikasi

import android.app.Notification
import android.app.NotificationManager
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.RecipeEntity
import com.example.wastecoaplikasi.data.UserEntity
import com.example.wastecoaplikasi.data.WasteCoDatabase
import com.example.wastecoaplikasi.viewmodel.WasteCoViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WasteCoFlowAuditTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val dao get() = WasteCoDatabase.getDatabase(context).wasteCoDao()

    @Before
    fun keepScreenAwakeDuringDemo() {
        compose.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    @Test
    fun signupRejectsMissingNameAndLoginRejectsWrongPassword() {
        val email = "audit-${UUID.randomUUID()}@example.test"
        waitForText("Forgot Password?")
        click("Login")
        waitForText("Email dan password tidak boleh kosong.")
        click("Sign Up")
        fill("qwerty@gmail.com", email)
        fill("123abc_", "Audit123")
        click("Sign Up")
        waitForText("Nama lengkap wajib diisi saat mendaftar.")
        fill("Masukkan nama Anda", "WasteCo Audit")
        click("Sign Up")
        waitForText("Pendaftaran berhasil!", substring = true)
        fill("123abc_", "wrong123")
        click("Login")
        waitForText("Password salah.", substring = true)
        capture("01-login-ditolak")
        navigate("Toggle Password")
        replace("wrong123", "Audit123")
        click("Login")
        waitForNavigation("Stock")
        capture("02-dashboard")
    }

    @Test
    fun stockFormRejectsZeroAndPersistsDecimalWithEdit() {
        signIn()
        val name = uniqueName("Radish")
        navigate("Stock")
        navigate("Add Item")
        fill("Ex: Tomatoes, eggs, etc", name)
        replace("1", "0")
        button("Save").assertIsNotEnabled()
        replace("0", "0.5")
        button("Save").assertIsEnabled()
        click("Save")
        waitForText("Fridge Stock")
        fill("Search Ingredients", name)
        waitForText(name)
        val saved = runBlocking { dao.observeAllFood().first().single { it.name == name } }
        assertEquals(0.5, saved.amount, 0.0)
        navigate("Edit stok")
        replace("0.5", "0.75")
        click("Save")
        compose.waitUntil(10_000) { runBlocking { dao.getFood(saved.id)?.amount == 0.75 } }
        waitForText("Fridge Stock")
        fill("Search Ingredients", name)
        waitForText("0.75 pcs")
        capture("03-stok-diedit")
    }

    @Test
    fun shoppingFormRejectsBlankNameAndUpdatesEstimateAfterPurchase() {
        signIn()
        val name = uniqueName("Audit Lime")
        val previousEstimate = runBlocking {
            dao.observeShoppingList().first().filterNot { it.isPurchased }
                .sumOf { (it.unitPrice ?: 0L) * it.amount }
        }
        navigate("Buy")
        navigate("Add Shopping Item")
        button("Add to List").assertIsNotEnabled()
        fill("Ex: Tomatoes, eggs, etc", name)
        fill("Ex: 1 pcs or 2 kg", "0.5 kg")
        fill("Harga per satuan (Rp, opsional)", "20000")
        click("Add to List")
        compose.waitUntil(10_000) {
            runBlocking { dao.observeShoppingList().first().any { it.name == name } }
        }
        val row = runBlocking { dao.observeShoppingList().first().single { it.name == name } }
        assertEquals(20_000L, row.unitPrice)
        val total = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("id-ID"))
            .format(previousEstimate + 10_000)
        waitForText("Estimasi belanja: Rp $total")
        fill("Search Item", name)
        waitForText("Qty: 0.5 kg")
        capture("04-estimasi-belanja")
        compose.onNode(isToggleable()).performClick()
        compose.waitUntil(10_000) { runBlocking { dao.getShoppingItem(row.id)?.isPurchased == true } }
        assertNotNull(runBlocking { dao.getPurchasedBatch(row.id) })
    }

    @Test
    fun overbuyingWarningPreservesDraftAndRequiresConfirmation() {
        signIn()
        val name = uniqueName("Audit Pear")
        runBlocking {
            dao.insertFood(FoodItemEntity(
                name = name, amount = 4.0, unit = "pcs", category = "Fruits",
                expirationDateMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(2)
            ))
        }
        navigate("Buy")
        navigate("Add Shopping Item")
        fill("Ex: Tomatoes, eggs, etc", name)
        fill("Ex: 1 pcs or 2 kg", "2 pcs")
        fill("Harga per satuan (Rp, opsional)", "5000")
        click("Add to List")
        waitForText("Stock is Still Available")
        assertEquals(0, runBlocking { dao.observeShoppingList().first().count { it.name == name } })
        capture("09-peringatan-belanja")
        click("Adjust Amount")
        waitForText("Add List")
        replace("2 pcs", "1 pcs")
        click("Add to List")
        waitForText("Stock is Still Available")
        click("Buy Anyway")
        compose.waitUntil(10_000) {
            runBlocking { dao.observeShoppingList().first().any { it.name == name } }
        }
        val row = runBlocking { dao.observeShoppingList().first().single { it.name == name } }
        assertEquals(1.0, row.amount, 0.0)
        assertEquals(5_000L, row.unitPrice)
    }

    @Test
    fun stockPhotoChoiceCanBeCancelledWithoutSaving() {
        signIn()
        navigate("Stock")
        navigate("Add Item")
        navigate("Add Picture")
        waitForText("Camera")
        compose.onNodeWithText("Gallery").assertIsDisplayed()
        capture("10-pilihan-foto-stok")
        pressBack()
        compose.onNodeWithText("Camera").assertDoesNotExist()
        button("Save").assertIsNotEnabled()
    }

    @Test
    fun recipeShowsGeminiFailureAndOfflineFallback() {
        signIn()
        navigate("Recipe")
        compose.waitUntil(10_000) {
            runBlocking { dao.observeAllFood().first().isNotEmpty() && dao.getAllRecipes().first().isNotEmpty() }
        }
        click("Create AI Recommendation")
        waitForText("Gemini sedang tidak tersedia.", substring = true)
        compose.onNodeWithText("Cook & Use Stock").assertIsDisplayed()
        capture("05-resep-offline")
    }

    @Test
    fun addingSelectedRecipeIngredientsKeepsStockAndLeavesUncheckedItemsOut() {
        signIn()
        val bean = uniqueName("Audit Bean")
        val barley = uniqueName("Audit Barley")
        val thyme = uniqueName("Audit Thyme")
        val recipe = RecipeEntity(
            title = uniqueName("Audit Recipe"),
            category = "Test",
            cookingTime = "5 Mins",
            ingredientsRaw = "$bean (2 pcs)|$barley (200 g)|$thyme (1 pcs)",
            stepsRaw = "Mix ingredients."
        )
        runBlocking {
            dao.insertFood(FoodItemEntity(
                name = bean, amount = 4.0, unit = "pcs", category = "Vegetables",
                expirationDateMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)
            ))
            dao.insertSingleRecipe(recipe)
        }
        navigate("Recipe")
        val list = compose.onNode(hasScrollAction())
        compose.waitUntil(10_000) {
            runBlocking { dao.getAllRecipes().first().any { it.title == recipe.title } }
        }
        list.performScrollToNode(hasText(recipe.title))
        compose.onNodeWithText(recipe.title).performClick()
        compose.onNodeWithText("Add 1 to List (No Stock Cut)").assertDoesNotExist()
        click("$barley (200 g)")
        capture("07-bahan-resep-dipilih")
        click("Add 1 to List (No Stock Cut)")
        compose.waitUntil(10_000) {
            runBlocking { dao.observeShoppingList().first().any { it.name == barley } }
        }
        val shopping = runBlocking { dao.observeShoppingList().first() }
        assertEquals(200.0, shopping.single { it.name == barley }.amount, 0.0)
        assertEquals(0, shopping.count { it.name == thyme })
        assertEquals(4.0, runBlocking { dao.getIngredientBatches(bean).single().amount }, 0.0)
    }

    @Test
    fun profileRejectsBlankNameThenPersistsAnEditAndLogsOut() {
        val email = "audit-${UUID.randomUUID()}@example.test"
        runBlocking { dao.registerUser(UserEntity(email = email, fullName = "WasteCo Audit", password = "Audit123")) }
        signIn(email)
        compose.onAllNodesWithContentDescription("Profile").onLast().performClick()
        click("Edit Profile Name")
        compose.onNode(hasSetTextAction and hasText("Display Name")).performTextClearance()
        button("Save").assertIsNotEnabled()
        fill("Display Name", "Audit Renamed")
        click("Save")
        waitForText("Audit Renamed")
        compose.waitUntil(10_000) { runBlocking { dao.getUserByEmail(email)?.fullName == "Audit Renamed" } }
        capture("08-profil-diedit")
        click("Log Out")
        click("Yes, Log Out")
        waitForText("Forgot Password?")
    }

    @Test
    fun urgentStockPostsNotificationWithRecipeAction() {
        signIn()
        val ingredient = uniqueName("Audit Pumpkin")
        runBlocking {
            dao.insertFood(FoodItemEntity(
                name = ingredient, amount = 1.0, unit = "pcs", category = "Vegetables",
                expirationDateMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(2)
            ))
        }
        navigate("Notifications")
        click("Test Push H-3")
        val manager = context.getSystemService(NotificationManager::class.java)
        compose.waitUntil(10_000) { manager.activeNotifications.any { it.id == 301 } }
        val notification = manager.activeNotifications.single { it.id == 301 }.notification
        assertNotNull(notification.contentIntent)
        assertEquals("Don't Let Food Go to Waste!", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        manager.cancel(301)
    }

    private fun signIn(email: String = "audit@example.test") {
        compose.runOnUiThread {
            ViewModelProvider(compose.activity)[WasteCoViewModel::class.java].apply {
                userName = "WasteCo Audit"
                userEmail = email
                isLoggedIn = true
            }
        }
        waitForNavigation("Stock")
    }

    private fun waitForNavigation(label: String) =
        compose.waitUntilAtLeastOneExists(hasContentDescription(label), 10_000)

    private fun navigate(label: String) = compose.onNodeWithContentDescription(label).performClick()
    private fun button(label: String) = compose.onAllNodes(hasText(label) and hasClickAction()).onLast()
    private fun click(label: String) = button(label).performClick()
    private fun fill(label: String, newValue: String) =
        compose.onNode(hasSetTextAction and hasText(label)).performTextReplacement(newValue)

    private fun replace(oldValue: String, newValue: String) = fill(oldValue, newValue)
    private val hasSetTextAction get() = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetText)

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), 10_000)

    private fun uniqueName(prefix: String): String = "$prefix ${UUID.randomUUID().toString().take(6)}"

    private fun capture(name: String) {
        compose.waitForIdle()
        val directory = File(context.filesDir, "audit-demo").apply { mkdirs() }
        val screenshot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(directory, "$name.png").outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            screenshot.recycle()
        }
    }
}
