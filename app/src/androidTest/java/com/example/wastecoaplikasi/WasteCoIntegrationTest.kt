package com.example.wastecoaplikasi

import android.app.Notification
import android.app.NotificationManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.GeminiRecipeService
import com.example.wastecoaplikasi.data.WasteCoDatabase
import com.example.wastecoaplikasi.data.createStockCameraPhoto
import com.example.wastecoaplikasi.data.discardStockCameraPhoto
import com.example.wastecoaplikasi.data.persistStockPhoto
import com.example.wastecoaplikasi.data.readStockPhoto
import com.example.wastecoaplikasi.worker.ExpirationCheckWorker
import java.io.File
import java.io.IOException
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WasteCoIntegrationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun geminiRequestUsesJsonSchemaAndAcceptsSplitResponse() = runBlocking {
        val result = GeminiRecipeService.generateRecipeFromStock(listOf(food("Tomatoes", 2)), "fake-key") { key, request ->
            assertEquals("fake-key", key)
            val prompt = request.getJSONArray("contents").getJSONObject(0)
                .getJSONArray("parts").getJSONObject(0).getString("text")
            assertTrue(prompt.contains("Tomatoes (2 pcs)"))
            val config = request.getJSONObject("generationConfig")
            assertEquals("application/json", config.getString("responseMimeType"))
            assertEquals("title", config.getJSONObject("responseJsonSchema").getJSONArray("required").getString(0))
            geminiResponse("""{"title":"Sup Tomat","ingredients":["Tomatoes (2 pcs)"],""", """"steps":["Rebus tomat"]}""")
        }.getOrThrow()
        assertTrue(result.isAiGenerated)
        assertEquals("Sup Tomat", result.title)
        assertEquals(listOf("Tomatoes (2 pcs)"), result.getIngredientsList())
    }

    @Test
    fun geminiRejectsMissingKeyMalformedResponseAndNetworkErrors() = runBlocking {
        val stock = listOf(food("Tomatoes", 2))
        val noKey = GeminiRecipeService.generateRecipeFromStock(stock, "") { _, _ -> error("Unexpected request") }
        assertTrue(noKey.exceptionOrNull() is IllegalStateException)
        val malformed = GeminiRecipeService.generateRecipeFromStock(stock, "fake-key") { _, _ ->
            geminiResponse("""{"title":"Sup","ingredients":[],"steps":["Rebus"]}""")
        }
        assertTrue(malformed.isFailure)
        val offline = GeminiRecipeService.generateRecipeFromStock(stock, "fake-key") { _, _ -> throw IOException("offline") }
        assertTrue(offline.exceptionOrNull() is IOException)
    }

    @Test
    fun cameraAndGalleryPhotosPersistAfterOriginalFilesAreRemoved() = runBlocking {
        val camera = createStockCameraPhoto(context)
        val imports = File(context.filesDir, "food_photos").apply { mkdirs() }
        val galleryFile = File.createTempFile("gallery_", ".png", imports)
        val gallery = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", galleryFile)
        val savedFiles = mutableListOf<File>()
        try {
            for (source in listOf(camera, gallery)) {
                val bitmap = Bitmap.createBitmap(12, 8, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.GREEN)
                checkNotNull(context.contentResolver.openOutputStream(source)).use {
                    assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                bitmap.recycle()
                val saved = Uri.parse(checkNotNull(persistStockPhoto(context, source)))
                savedFiles += File(checkNotNull(saved.path))
                if (source == camera) discardStockCameraPhoto(context, source) else assertTrue(galleryFile.delete())
                assertNull(readStockPhoto(context, source))
                val restored = checkNotNull(readStockPhoto(context, saved))
                assertEquals(12, restored.width)
                assertEquals(Color.GREEN, restored.getPixel(0, 0))
                restored.recycle()
            }
            assertNotEquals(savedFiles[0], savedFiles[1])
        } finally {
            discardStockCameraPhoto(context, camera)
            galleryFile.delete()
            savedFiles.forEach { it.delete() }
        }
    }

    @Test
    fun invalidOrCancelledPhotoDoesNotLeaveStoredFile() {
        val camera = createStockCameraPhoto(context)
        val savedDirectory = File(context.filesDir, "food_photos")
        val before = savedDirectory.list()?.toSet().orEmpty()
        try {
            checkNotNull(context.contentResolver.openOutputStream(camera)).use { it.write(byteArrayOf(1, 2, 3)) }
            assertNull(persistStockPhoto(context, camera))
            assertEquals(before, savedDirectory.list()?.toSet().orEmpty())
        } finally {
            discardStockCameraPhoto(context, camera)
        }
        assertNull(persistStockPhoto(context, camera))
    }

    @Test
    fun activityRegistersOneDailyReminderWithWorkManager() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val worker = runBlocking {
                withTimeout(10_000) {
                    WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow("WasteCoDailyExpiryCheck")
                        .first { work -> work.any { !it.state.isFinished } }
                        .single { !it.state.isFinished }
                }
            }
            assertEquals(TimeUnit.DAYS.toMillis(1), worker.periodicityInfo?.repeatIntervalMillis)
        }
    }

    @Test
    fun workManagerReminderHonorsDeviceNotificationPermission() = runBlocking {
        val dao = WasteCoDatabase.getDatabase(context).wasteCoDao()
        val name = "Worker audit ${UUID.randomUUID()}"
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel(ExpirationCheckWorker.NOTIFICATION_ID)
        dao.insertFood(food(name, 1).copy(expirationDateMillis = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis))
        val item = dao.getIngredientBatches(name).single()
        try {
            val workManager = WorkManager.getInstance(context)
            val request = OneTimeWorkRequestBuilder<ExpirationCheckWorker>().build()
            workManager.enqueue(request)
            val completed = withTimeout(20_000) {
                workManager.getWorkInfoByIdFlow(request.id).filterNotNull().first { it.state.isFinished }
            }
            assertEquals(WorkInfo.State.SUCCEEDED, completed.state)
            val notification = manager.activeNotifications
                .singleOrNull { it.id == ExpirationCheckWorker.NOTIFICATION_ID }?.notification
            if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                assertNotNull(notification?.contentIntent)
                assertTrue(notification?.extras?.getCharSequence(Notification.EXTRA_TEXT).toString().contains(name))
            } else {
                assertNull(notification)
            }
        } finally {
            manager.cancel(ExpirationCheckWorker.NOTIFICATION_ID)
            dao.deleteFood(item)
        }
    }

    private fun food(name: String, daysAway: Int) = FoodItemEntity(
        name = name, amount = 2.0, unit = "pcs", category = "Vegetables",
        expirationDateMillis = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, daysAway) }.timeInMillis
    )

    private fun geminiResponse(vararg parts: String): JSONObject {
        val text = JSONArray(parts.map { JSONObject().put("text", it) })
        return JSONObject().put("candidates", JSONArray()
            .put(JSONObject().put("content", JSONObject().put("parts", text))))
    }
}
