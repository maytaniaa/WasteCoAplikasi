package com.example.wastecoaplikasi

import com.example.wastecoaplikasi.data.IngredientQuantity
import com.example.wastecoaplikasi.data.convertStockAmount
import com.example.wastecoaplikasi.data.formatStockAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IngredientQuantityTest {
    @Test
    fun acceptsFractionsAndDecimalCommas() {
        assertEquals(IngredientQuantity("Onion", 0.5, "pc"), IngredientQuantity.parse("Onion (1/2 pc)"))
        assertEquals(IngredientQuantity("Rice", 1.5, "kg"), IngredientQuantity.parse("Rice (1,5 kg)"))
        assertEquals("1.5", formatStockAmount(1.50))
    }

    @Test
    fun rejectsMissingZeroAndInvalidMeasures() {
        for (text in listOf("Salt", "Rice (0 kg)", "Rice (1/0 kg)", "Rice (-1 kg)", "Rice (1)")) {
            assertNull(text, IngredientQuantity.parse(text))
        }
    }

    @Test
    fun convertsOnlyCompatibleFiniteMeasures() {
        assertEquals(0.5, convertStockAmount(500.0, "grams", "kg")!!, 0.00001)
        assertEquals(1500.0, convertStockAmount(1.5, "l", "ml")!!, 0.00001)
        assertNull(convertStockAmount(1.0, "pcs", "kg"))
        assertNull(convertStockAmount(Double.NaN, "kg", "g"))
    }
}
