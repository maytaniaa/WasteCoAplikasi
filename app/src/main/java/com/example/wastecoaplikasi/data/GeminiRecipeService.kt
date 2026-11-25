package com.example.wastecoaplikasi.data

import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.generationConfig
import org.json.JSONObject

object GeminiRecipeService {

    // Ganti dengan API Key dari Google AI Studio (https://aistudio.google.com/apikey)
    private const val GEMINI_API_KEY = "AQ.Ab8RN6IIMt2EijJPsNNTIOWWTYhqnKsiEMwG-wdIA6alouGRNg"

    suspend fun generateRecipeFromStock(currentStock: List<FoodItemEntity>): Result<RecipeEntity> {
        return try {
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

            val model = GenerativeModel(
                modelName = "gemini-2.5-flash",
                apiKey = GEMINI_API_KEY,
                generationConfig = generationConfig {
                    temperature = 0.7f
                    responseMimeType = "application/json"
                }
            )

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

            val response = model.generateContent(prompt)
            val jsonText = response.text ?: throw Exception("Respons kosong dari Gemini AI")

            val json = JSONObject(jsonText)
            val title = json.getString("title")
            val category = json.optString("category", "AI Special")
            val cookingTime = json.optString("cookingTime", "20 Mins")

            val ingredientsArray = json.getJSONArray("ingredients")
            val ingredientsList = mutableListOf<String>()
            for (i in 0 until ingredientsArray.length()) {
                ingredientsList.add(ingredientsArray.getString(i))
            }

            val stepsArray = json.getJSONArray("steps")
            val stepsList = mutableListOf<String>()
            for (i in 0 until stepsArray.length()) {
                stepsList.add(stepsArray.getString(i))
            }

            val recipeEntity = RecipeEntity(
                title = title,
                category = category,
                cookingTime = cookingTime,
                ingredientsRaw = ingredientsList.joinToString("|"),
                stepsRaw = stepsList.joinToString("|"),
                isAiGenerated = true
            )

            Result.success(recipeEntity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}