package com.example.wastecoaplikasi.data

import java.util.Calendar

internal fun FoodItemEntity.isExpiryReminderDue(nowMillis: Long = System.currentTimeMillis()): Boolean {
    val today = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val start = today.timeInMillis
    today.add(Calendar.DAY_OF_MONTH, 4)
    return expirationDateMillis >= start && expirationDateMillis < today.timeInMillis
}
