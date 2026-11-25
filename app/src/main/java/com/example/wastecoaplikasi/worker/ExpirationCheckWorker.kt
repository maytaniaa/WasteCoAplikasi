package com.example.wastecoaplikasi.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.wastecoaplikasi.data.ExpiryStatus
import com.example.wastecoaplikasi.data.WasteCoDatabase
import kotlinx.coroutines.flow.first

class ExpirationCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val dao = WasteCoDatabase.getDatabase(applicationContext).wasteCoDao()
        val allFood = dao.observeAllFood().first()
        val urgentItems = allFood.filter { it.getStatus() != ExpiryStatus.GOOD }

        if (urgentItems.isNotEmpty()) {
            val names = urgentItems.take(3).joinToString(", ") { it.name }
            triggerLocalNotification(
                applicationContext,
                "Don't Let Food Go to Waste!", //[cite: 5]
                "Some of your food items ($names) are nearing their expiration date. Check your fridge!" //[cite: 5]
            )
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "wasteco_expiry_channel"

        fun triggerLocalNotification(context: Context, title: String, message: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Food Expiration Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                )
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), notification)
        }
    }
}