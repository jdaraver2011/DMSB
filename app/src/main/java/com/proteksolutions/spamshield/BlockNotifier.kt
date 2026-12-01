package com.proteksolutions.spamshield

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.proteksolutions.spamshield.data.PhoneNumbers
import java.util.Date

/** Posts a "call blocked" notification with one-tap Report buttons. */
object BlockNotifier {
    private const val CHANNEL_ID = "blocked_calls"
    private const val PAUSE_CHANNEL_ID = "pause_status"
    private const val PAUSE_NOTIFICATION_ID = 0x5053 // "PS"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID, "Blocked calls", NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Shown when SpamShield blocks a call" }
        val pauseChannel = NotificationChannel(
            PAUSE_CHANNEL_ID, "Blocking paused", NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Reminder while call blocking is temporarily paused" }
        context.getSystemService(NotificationManager::class.java)?.apply {
            createNotificationChannel(channel)
            createNotificationChannel(pauseChannel)
        }
    }

    /** Ongoing reminder while blocking is paused. Disappears on its own when the pause ends. */
    fun notifyPaused(context: Context, until: Long) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val remaining = until - System.currentTimeMillis()
        if (remaining <= 0) return cancelPaused(context)

        val time = DateFormat.getTimeFormat(context).format(Date(until))
        val notification = NotificationCompat.Builder(context, PAUSE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_block)
            .setContentTitle("Call blocking paused")
            .setContentText("All calls will ring until $time")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(remaining)
            .setContentIntent(activityIntent(context, MainActivity.ACTION_OPEN_HOME, null, PAUSE_NOTIFICATION_ID))
            .addAction(0, "Resume blocking",
                activityIntent(context, MainActivity.ACTION_RESUME, null, PAUSE_NOTIFICATION_ID + 1))
            .build()
        NotificationManagerCompat.from(context).notify(PAUSE_NOTIFICATION_ID, notification)
    }

    fun cancelPaused(context: Context) {
        NotificationManagerCompat.from(context).cancel(PAUSE_NOTIFICATION_ID)
    }

    fun notifyBlocked(context: Context, number: String?, reason: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val id = (number ?: "hidden").hashCode()
        val open = activityIntent(context, MainActivity.ACTION_OPEN_BLOCKED, number, id)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_block)
            .setContentTitle("Blocked ${PhoneNumbers.format(number)}")
            .setContentText(reason)
            .setContentIntent(open)
            .setAutoCancel(true)

        if (number != null) {
            builder.addAction(0, "Report 7726",
                activityIntent(context, MainActivity.ACTION_REPORT_7726, number, id + 1))
            builder.addAction(0, "Report FTC",
                activityIntent(context, MainActivity.ACTION_REPORT_FTC, number, id + 2))
        }
        NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    private fun activityIntent(context: Context, action: String, number: String?, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(action)
            .putExtra(MainActivity.EXTRA_NUMBER, number)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
