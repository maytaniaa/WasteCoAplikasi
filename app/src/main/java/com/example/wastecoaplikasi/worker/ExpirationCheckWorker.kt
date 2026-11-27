package com.example.wastecoaplikasi.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.wastecoaplikasi.MainActivity
import com.example.wastecoaplikasi.data.isExpiryReminderDue
import com.example.wastecoaplikasi.data.WasteCoDatabase
import kotlinx.coroutines.flow.first

class ExpirationCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val dao = WasteCoDatabase.getDatabase(applicationContext).wasteCoDao()
        val allFood = dao.observeAllFood().first()
        val urgentItems = allFood.filter { it.isExpiryReminderDue() }

        if (urgentItems.isNotEmpty()) {
            val names = urgentItems.take(3).joinToString(", ") { it.name }
            triggerLocalNotification(
                applicationContext,
                "Don't Let Food Go to Waste!", //[cite: 5]
                "Some of your food items ($names) are nearing their expiration date. Tap to open recipes.",
                urgentItems.map { it.id }.toIntArray()
            )
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "wasteco_expiry_channel"
        internal const val NOTIFICATION_ID = 301

        const val EXTRA_INGREDIENT_IDS = "expiry_ingredient_ids"

        fun triggerLocalNotification(context: Context, title: String, message: String, itemIds: IntArray = intArrayOf()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return

            val notifications = NotificationManagerCompat.from(context)
            if (!notifications.areNotificationsEnabled()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Food Expiration Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                )
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
                if (manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return
            }

            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_INGREDIENT_IDS, itemIds)
            val openRecipes = PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openRecipes)
                .build()

            try {
                notifications.notify(NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // Android can revoke posting permission between the check and the post.
            }
        }
    }
}
