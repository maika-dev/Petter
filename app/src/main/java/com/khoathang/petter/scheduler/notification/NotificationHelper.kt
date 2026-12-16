package com.khoathang.petter.scheduler.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.khoathang.petter.MainActivity
import com.khoathang.petter.R
import com.khoathang.petter.shared.CheckInType

/**
 * Tạo kênh thông báo (NotificationChannel) và hiển thị thông báo sáng / tối.
 */
object NotificationHelper {

    private const val CHANNEL_ID = "petter_daily_reminder"
    private const val MORNING_NOTIFICATION_ID = 1001
    private const val EVENING_NOTIFICATION_ID = 1002

    fun ensureChannel(context: Context) {
        // minSdk = 26 nên NotificationChannel luôn được hỗ trợ
        val name = context.getString(R.string.notification_channel_name)
        val descriptionText = context.getString(R.string.notification_channel_desc)
        val channel = NotificationChannel(
            CHANNEL_ID,
            name,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = descriptionText
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    fun showDailyReminder(context: Context, type: CheckInType) {
        // Trên Android 13+ (API 33+), nếu chưa được cấp quyền thì không gửi thông báo để tránh crash
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val title = when (type) {
            CheckInType.MORNING -> context.getString(R.string.notification_morning_title)
            CheckInType.EVENING -> context.getString(R.string.notification_evening_title)
        }
        val body = when (type) {
            CheckInType.MORNING -> context.getString(R.string.notification_morning_body)
            CheckInType.EVENING -> context.getString(R.string.notification_evening_body)
        }

        // Bấm vào thông báo sẽ mở MainActivity
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            type.ordinal,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val notificationId = if (type == CheckInType.MORNING) {
            MORNING_NOTIFICATION_ID
        } else {
            EVENING_NOTIFICATION_ID
        }
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
