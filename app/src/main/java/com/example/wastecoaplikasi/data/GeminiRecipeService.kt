package com.example.wastecoaplikasi.data

import com.example.wastecoaplikasi.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object GeminiRecipeService {
    suspend fun generateRecipeFromStock(stock: List<FoodItemEntity>): Result<RecipeEntity> =
        generateRecipeFromStock(stock, BuildConfig.GEMINI_API_KEY, ::requestRecipe)

    internal suspend fun generateRecipeFromStock(
        stock: List<FoodItemEntity>,
        key: String,
        request: (String, JSONObject) -> JSONObject
    ): Result<RecipeEntity> =
        withContext(Dispatchers.IO) {
            if (key.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Gemini is not configured"))
            }

            try {
                val ingredientList = stock.joinToString("\n") {
                    "- ${it.name} (${formatStockAmount(it.amount)} ${it.unit})"
                }
                val prompt = """
                    Buat satu resep praktis dalam bahasa Indonesia berdasarkan daftar stok berikut.
                    Daftar diurutkan dari yang paling dekat kedaluwarsa. Prioritaskan bahan teratas.
                    Pada daftar ingredients, pertahankan nama asli bahan stok apa pun bahasanya.
                    Gunakan format Nama (jumlah satuan) dengan jumlah numerik dan satuan yang jelas.
                    Kembalikan JSON yang berisi title, category, cookingTime, ingredients (array teks)
                    dan steps (array teks). Jangan sertakan tanda | dalam teks.
                    $ingredientList
                """.trimIndent()
                val requestBody = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().put("parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )))
                    put("generationConfig", JSONObject()
                        .put("responseMimeType", "application/json")
                        .put("responseJsonSchema", JSONObject()
                            .put("type", "object")
                            .put("properties", JSONObject().apply {
                                for (field in listOf("title", "category", "cookingTime")) {
                                    put(field, JSONObject().put("type", "string"))
                                }
                                for (field in listOf("ingredients", "steps")) {
                                    put(field, JSONObject().put("type", "array").put("minItems", 1)
                                        .put("items", JSONObject().put("type", "string")))
                                }
                            })
                            .put("required", JSONArray(listOf("title", "ingredients", "steps")))))
                }
                val response = request(key, requestBody)
                val parts = response.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts")
                val recipe = JSONObject((0 until parts.length()).joinToString("") {
                    parts.getJSONObject(it).optString("text")
                })
                Result.success(geminiRecipe(
                    title = recipe.getString("title"),
                    category = recipe.optString("category", "AI Special"),
                    cookingTime = recipe.optString("cookingTime", "20 Mins"),
                    ingredients = recipe.getJSONArray("ingredients").strings(),
                    steps = recipe.getJSONArray("steps").strings()
                ))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    private fun requestRecipe(key: String, body: JSONObject): JSONObject {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", key)
            connection.doOutput = true
            connection.connectTimeout = 12_000
            connection.readTimeout = 20_000
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) {
                val errBody = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IOException("Gemini request failed ($code): $errBody")
            }
            return connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONArray.strings(): List<String> = List(length()) { index -> get(index) as String }
}
