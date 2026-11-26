package com.example.wastecoaplikasi.data

import java.util.Locale
import kotlin.math.abs

internal fun formatStockAmount(value: Double): String =
    if (value.isFinite()) value.toBigDecimal().stripTrailingZeros().toPlainString() else value.toString()

data class IngredientQuantity(val name: String, val amount: Double, val unit: String) {
    companion object {
        private val measuredIngredient = Regex("""^(.+?)\s*\(\s*(\d+(?:[.,]\d+)?(?:/\d+)?)\s+([^()]+?)\s*\)$""")

        fun parse(text: String): IngredientQuantity? {
            val match = measuredIngredient.matchEntire(text.trim()) ?: return null
            val (name, rawAmount, unit) = match.destructured
            val pieces = rawAmount.replace(',', '.').split('/')
            val amount = (pieces[0].toDoubleOrNull() ?: return null) /
                (if (pieces.size == 2) pieces[1].toDoubleOrNull() ?: return null else 1.0)
            if (!amount.isFinite() || amount <= 0.0) return null
            return IngredientQuantity(name.trim(), amount, unit.trim())
        }
    }
}

private data class StockUnit(val dimension: String, val scale: Double)

private fun stockUnit(unit: String): StockUnit {
    val normalized = unit.trim().lowercase(Locale.ROOT)
    return when (normalized) {
        "g", "gr", "gram", "grams" -> StockUnit("mass", 1.0)
        "kg", "kilogram", "kilograms" -> StockUnit("mass", 1000.0)
        "ml", "mls", "milliliter", "milliliters" -> StockUnit("volume", 1.0)
        "l", "lt", "ltr", "liter", "liters" -> StockUnit("volume", 1000.0)
        "pc", "pcs", "piece", "pieces", "buah" -> StockUnit("count", 1.0)
        "clove", "cloves" -> StockUnit("clove", 1.0)
        "tbsp", "tablespoon", "tablespoons" -> StockUnit("tablespoon", 1.0)
        "tsp", "teaspoon", "teaspoons" -> StockUnit("teaspoon", 1.0)
        else -> StockUnit("unit:$normalized", 1.0)
    }
}

internal fun convertStockAmount(amount: Double, from: String, to: String): Double? {
    if (from.isBlank() || to.isBlank() || !amount.isFinite()) return null
    val source = stockUnit(from)
    val destination = stockUnit(to)
    if (source.dimension != destination.dimension) return null
    return (amount * source.scale / destination.scale).takeIf { it.isFinite() }
}

internal fun sameStockAmount(first: Double, second: Double): Boolean =
    abs(first - second) <= maxOf(Math.ulp(first), Math.ulp(second)) * 4
