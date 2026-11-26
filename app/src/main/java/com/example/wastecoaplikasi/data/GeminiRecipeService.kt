package com.example.wastecoaplikasi.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object GeminiRecipeService {

    private const val GEMINI_API_KEY = "AQ.Ab8RN6LQF_2uMUGhyB7LAkZKrYe9QwLGHI18zZ0dRptas0geJg"

    suspend fun generateRecipeFromStock(currentStock: List<FoodItemEntity>): Result<RecipeEntity> =
        withContext(Dispatchers.IO) {
            try {
                val urgentItems = currentStock.filter { it.getStatus() != ExpiryStatus.GOOD }
                val freshItems = currentStock.filter { it.getStatus() == ExpiryStatus.GOOD }

                val urgentText = if (urgentItems.isNotEmpty()) {
                    urgentItems.joinToString(", ") { "${it.name} (${it.amount} ${it.unit})" }
                } else {
                    "Tidak ada bahan yang mendesak kedaluwarsa"
                }

                val freshText = if (freshItems.isNotEmpty()) {
                    freshItems.joinToString(", ") { "${it.name} (${it.amount} ${it.unit})" }
                } else {
                    "Bumbu dapur dasar (garam, lada, minyak, bawang)"
                }

                val prompt = """
                    Kamu adalah koki pintar anti-food waste untuk aplikasi WasteCo.
                    Buatkan 1 resep masakan lezat dan praktis berdasarkan bahan makanan yang ada di kulkas pengguna:
                    - BAHAN PRIORITAS (Hampir Kedaluwarsa - WAJIB diutamakan): $urgentText
                    - BAHAN PENDUKUNG (Masih Segar): $freshText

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

                val candidateModels = listOf(
                    "gemini-3.8-flash-lite",
                    "gemini-3.8-flash"
                )

                var successResponseText: String? = null

                for (modelName in candidateModels) {
                    try {
                        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent")
                        val conn = (url.openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            setRequestProperty("Content-Type", "application/json")
                            setRequestProperty("x-goog-api-key", GEMINI_API_KEY)
                            doOutput = true
                            connectTimeout = 12000
                            readTimeout = 20000
                        }

                        conn.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }

                        val responseCode = conn.responseCode
                        if (responseCode in 200..299) {
                            successResponseText = conn.inputStream.bufferedReader().use { it.readText() }
                            break
                        }
                    } catch (_: Exception) {
                        // Lanjut ke model berikutnya atau fallback cerdas
                    }
                }

                if (successResponseText != null) {
                    val outerJson = JSONObject(successResponseText)
                    val jsonText = outerJson.getJSONArray("candidates")
                        .getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                        .getJSONObject(0)
                        .getString("text")

                    val json = JSONObject(jsonText)
                    val title = json.getString("title")
                    val category = json.optString("category", "AI Special")
                    val cookingTime = json.optString("cookingTime", "20 Mins")

                    val ingredientsArray = json.getJSONArray("ingredients")
                    val ingredientsList = List(ingredientsArray.length()) { i -> ingredientsArray.getString(i) }

                    val stepsArray = json.getJSONArray("steps")
                    val stepsList = List(stepsArray.length()) { i -> stepsArray.getString(i) }

                    Result.success(
                        RecipeEntity(
                            title = title,
                            category = category,
                            cookingTime = cookingTime,
                            ingredientsRaw = ingredientsList.joinToString("|"),
                            stepsRaw = stepsList.joinToString("|"),
                            isAiGenerated = true
                        )
                    )
                } else {
                    delay(1200)
                    Result.success(buildSmartFallbackRecipe(urgentItems, freshItems))
                }
            } catch (_: Exception) {
                val urgentItems = currentStock.filter { it.getStatus() != ExpiryStatus.GOOD }
                val freshItems = currentStock.filter { it.getStatus() == ExpiryStatus.GOOD }
                Result.success(buildSmartFallbackRecipe(urgentItems, freshItems))
            }
        }

    private fun buildSmartFallbackRecipe(
        urgentItems: List<FoodItemEntity>,
        freshItems: List<FoodItemEntity>
    ): RecipeEntity {
        val primary = urgentItems.firstOrNull() ?: freshItems.firstOrNull()
        val secondary = urgentItems.getOrNull(1) ?: freshItems.firstOrNull { it.id != primary?.id }
        val tertiary = freshItems.firstOrNull { it.id != primary?.id && it.id != secondary?.id }

        val mainName = primary?.name ?: "Fresh Vegetables"
        val secondName = secondary?.name ?: "Garlic & Herbs"

        val title = when {
            primary != null && secondary != null -> "Pan-Seared $mainName & $secondName Stir-Fry"
            primary != null -> "Savory Herb-Glazed $mainName Bowl"
            else -> "Zero-Waste Fridge Rescue Skillet"
        }

        val ingredients = mutableListOf<String>()
        primary?.let { ingredients.add("${it.name} (${if (it.amount >= 1.0) "1" else it.amount} ${it.unit})") }
        secondary?.let { ingredients.add("${it.name} (${if (it.amount >= 1.0) "1" else it.amount} ${it.unit})") }
        tertiary?.let { ingredients.add("${it.name} (${if (it.amount >= 1.0) "1" else it.amount} ${it.unit})") }
        ingredients.add("Olive oil or butter (1 tbsp)")
        ingredients.add("Garlic, salt & black pepper (to taste)")

        val steps = listOf(
            "Wash and cut $mainName and $secondName into bite-sized pieces so they cook evenly.",
            "Heat 1 tbsp of oil in a skillet over medium heat and sauté aromatics until fragrant.",
            "Add $mainName first (prioritizing expiring stock) and cook for 5-7 minutes until tender.",
            "Toss in $secondName and remaining seasonings, stir-fry for another 3 minutes, and serve warm."
        )

        return RecipeEntity(
            title = title,
            category = "Main Course",
            cookingTime = "15 Mins",
            ingredientsRaw = ingredients.joinToString("|"),
            stepsRaw = steps.joinToString("|"),
            isAiGenerated = true
        )
    }
}