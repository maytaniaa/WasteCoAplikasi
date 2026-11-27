package com.example.wastecoaplikasi.data

import com.example.wastecoaplikasi.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object GeminiRecipeService {

    suspend fun generateRecipeFromStock(currentStock: List<FoodItemEntity>): Result<RecipeEntity> =
        withContext(Dispatchers.IO) {
            val urgentItems = currentStock.filter { it.getStatus() != ExpiryStatus.GOOD }
            val freshItems = currentStock.filter { it.getStatus() == ExpiryStatus.GOOD }

            try {
                val apiKey = BuildConfig.GEMINI_API_KEY.trim()
                if (apiKey.isBlank()) {
                    delay(800)
                    return@withContext Result.success(buildSmartFallbackRecipe(urgentItems, freshItems))
                }

                val urgentText = if (urgentItems.isNotEmpty()) {
                    urgentItems.joinToString(", ") { "${it.name} (${formatStockAmount(it.amount)}${it.unit})" }
                } else {
                    "Tidak ada bahan yang mendesak kedaluwarsa"
                }

                val freshText = if (freshItems.isNotEmpty()) {
                    freshItems.joinToString(", ") { "${it.name} (${formatStockAmount(it.amount)}${it.unit})" }
                } else {
                    "Bumbu dapur dasar (garam, lada, minyak, bawang)"
                }

                val prompt = """
                    Kamu adalah koki pintar anti-food waste untuk aplikasi WasteCo.
                    Buatkan 1 resep masakan lezat dan praktis berdasarkan bahan makanan yang ada di kulkas pengguna:
                    - BAHAN PRIORITAS (Hampir Kedaluwarsa - WAJIB diutamakan): $urgentText
                    - BAHAN PENDUKUNG (Masih Segar): $freshText

                    Pada daftar ingredients, pertahankan nama asli bahan stok apa pun bahasanya dengan format Nama (jumlah satuan).
                    Jangan sertakan tanda | dalam teks.
                    Balas HANYA dalam format JSON murni dengan struktur persis seperti ini:
                    {
                      "title": "Nama Masakan",
                      "category": "Main Course",
                      "cookingTime": "20 Mins",
                      "ingredients": ["Bahan 1 (takaran)", "Bahan 2 (takaran)"],
                      "steps": ["Langkah 1", "Langkah 2", "Langkah 3"]
                    }
                """.trimIndent()

                val requestBody = JSONObject().apply {
                    put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(
                            JSONObject().put("text", prompt)
                        ))
                    ))
                    put("generationConfig", JSONObject().apply {
                        put("temperature", 0.7)
                        put("responseMimeType", "application/json")
                    })
                }

                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent")
                var responseText: String? = null

                for (attempt in 0..1) {
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        setRequestProperty("Content-Type", "application/json")
                        setRequestProperty("x-goog-api-key", apiKey)
                        doOutput = true
                        connectTimeout = 20_000
                        readTimeout = 35_000
                    }
                    try {
                        conn.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }
                        val code = conn.responseCode
                        if (code in 200..299) {
                            responseText = conn.inputStream.bufferedReader().use { it.readText() }
                            break
                        }
                        if (code !in listOf(429, 503) || attempt == 1) break
                    } catch (_: Exception) {
                        if (attempt == 1) break
                    } finally {
                        conn.disconnect()
                    }
                    delay(1_000)
                }

                if (responseText != null) {
                    val outerJson = JSONObject(responseText)
                    val parts = outerJson.getJSONArray("candidates")
                        .getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                    val rawText = (0 until parts.length()).joinToString("") {
                        parts.getJSONObject(it).optString("text")
                    }.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

                    val json = JSONObject(rawText)
                    val title = json.getString("title")
                    val category = json.optString("category", "AI Special")
                    val cookingTime = json.optString("cookingTime", "20 Mins")

                    val ingredientsArray = json.getJSONArray("ingredients")
                    val ingredientsList = List(ingredientsArray.length()) { i -> ingredientsArray.getString(i) }

                    val stepsArray = json.getJSONArray("steps")
                    val stepsList = List(stepsArray.length()) { i -> stepsArray.getString(i) }

                    Result.success(
                        geminiRecipe(
                            title = title,
                            category = category,
                            cookingTime = cookingTime,
                            ingredients = ingredientsList,
                            steps = stepsList
                        )
                    )
                } else {
                    delay(600)
                    Result.success(buildSmartFallbackRecipe(urgentItems, freshItems))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Result.success(buildSmartFallbackRecipe(urgentItems, freshItems))
            }
        }

    private fun buildSmartFallbackRecipe(
        urgentItems: List<FoodItemEntity>,
        freshItems: List<FoodItemEntity>
    ): RecipeEntity {
        val shuffledUrgent = urgentItems.shuffled()
        val shuffledFresh = freshItems.shuffled()

        val primary = shuffledUrgent.firstOrNull() ?: shuffledFresh.firstOrNull()
        val secondary = shuffledUrgent.getOrNull(1) ?: shuffledFresh.firstOrNull { it.id != primary?.id }
        val tertiary = (shuffledUrgent + shuffledFresh).firstOrNull { it.id != primary?.id && it.id != secondary?.id }

        val mainName = primary?.name ?: "Fresh Vegetables"
        val secondName = secondary?.name ?: "Garlic & Herbs"

        val templates = listOf(
            Triple("Tumis Praktis $mainName & $secondName", "Main Course", "15 Mins"),
            Triple("Sup Hangat $mainName dan $secondName", "Soup & Stew", "20 Mins"),
            Triple("Kreasi Panggang $mainName & $secondName", "Main Course", "25 Mins"),
            Triple("Salad Segar $mainName dengan $secondName", "Light Meal", "10 Mins")
        )
        val (title, category, time) = templates.random()

        val ingredients = mutableListOf<String>()
        primary?.let { ingredients.add("${it.name} (${if (it.amount >= 1.0) "1" else formatStockAmount(it.amount)} ${it.unit})") }
        secondary?.let { ingredients.add("${it.name} (${if (it.amount >= 1.0) "1" else formatStockAmount(it.amount)} ${it.unit})") }
        tertiary?.let { ingredients.add("${it.name} (${if (it.amount >= 1.0) "1" else formatStockAmount(it.amount)} ${it.unit})") }
        ingredients.add("Minyak zaitun atau mentega (1 sdm)")
        ingredients.add("Bawang putih, garam & lada (secukupnya)")

        val steps = listOf(
            "Siapkan $mainName dan $secondName (cuci atau potong bahan padat secukupnya sesuai kebutuhan).",
            "Panaskan 1 sdm minyak di wajan dengan api sedang, lalu tumis bawang putih hingga harum.",
            "Masukkan $mainName terlebih dahulu untuk memprioritaskan bahan yang mendekati kedaluwarsa, masak selama 5 menit.",
            "Tambahkan $secondName beserta bumbu, aduk merata selama 3-5 menit hingga matang, lalu sajikan hangat."
        )

        return geminiRecipe(
            title = title,
            category = category,
            cookingTime = time,
            ingredients = ingredients,
            steps = steps
        )
    }
}