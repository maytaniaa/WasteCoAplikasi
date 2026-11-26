package com.example.wastecoaplikasi

import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.data.isExpiryReminderDue
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpiryReminderTest {
    @Test
    fun includesTodayThroughDayThreeOnly() {
        val now = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.NOVEMBER, 26, 18, 0)
        }
        for (offset in -1..4) {
            val expiry = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, offset)
                set(Calendar.HOUR_OF_DAY, 8)
            }
            val batch = FoodItemEntity(name = "Tomat", amount = 2.0, unit = "pcs",
                category = "Sayur", expirationDateMillis = expiry.timeInMillis)
            assertEquals("calendar offset $offset", offset in 0..3, batch.isExpiryReminderDue(now.timeInMillis))
        }
    }
}
