package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object ReminderScheduler {
    const val CHANNEL_REMINDERS = "creator_upload_reminders"
    const val CHANNEL_MONITOR = "creator_live_monitor"

    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_PLATFORM = "extra_platform"
    const val EXTRA_POST_ID = "extra_post_id"
    const val EXTRA_NOTIFICATION_ID = "extra_notif_id"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.channel_reminder_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Exact upload time reminders with one-tap Upload Now action."
                enableVibration(true)
            }
            val monitorChannel = NotificationChannel(
                CHANNEL_MONITOR,
                context.getString(R.string.channel_monitor_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Proactive AI channel monitoring alerts when something needs fixing."
            }
            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(monitorChannel)
        }
    }

    fun scheduleUploadReminder(
        context: Context,
        postId: String,
        title: String,
        platform: String,
        triggerAtEpochMs: Long
    ) {
        if (triggerAtEpochMs <= System.currentTimeMillis() + 5_000L) return
        ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reqCode = postId.hashCode()
        val intent = Intent(context, UploadReminderReceiver::class.java).apply {
            putExtra(EXTRA_POST_ID, postId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_PLATFORM, platform)
            putExtra(EXTRA_NOTIFICATION_ID, reqCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pi)
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pi)
        }
    }

    fun cancelUploadReminder(context: Context, postId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, UploadReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            postId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pi)
    }

    fun schedulePeriodicMonitor(context: Context, enabled: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ChannelMonitorReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            778899,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!enabled) {
            alarmManager.cancel(pi)
            return
        }
        ensureChannels(context)
        val intervalMs = AlarmManager.INTERVAL_HOUR * 3
        val firstTrigger = System.currentTimeMillis() + intervalMs
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            firstTrigger,
            intervalMs,
            pi
        )
    }

    fun postMonitorAlertNotification(context: Context, title: String, message: String, id: Int = 9001) {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_MONITOR)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

class UploadReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "Scheduled Video Ready"
        val platform = intent.getStringExtra(ReminderScheduler.EXTRA_PLATFORM) ?: "YouTube"
        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, 4401)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "queue")
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Sir, Upload Time ($platform)!")
            .setContentText("Ready to post: $title")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Sir, it's time to publish \"$title\" on $platform. Tap Upload Now to open CreatorPilot."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPi)
            .addAction(R.mipmap.ic_launcher, "Upload Now", contentPi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(notifId, notification)
    }
}

class ChannelMonitorReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.postMonitorAlertNotification(
            context = context,
            title = "CreatorPilot Live Monitor",
            message = "Sir, waqt ho gaya hai — channel health, upload queue aur pending AI fixes check karein.",
            id = 9002
        )
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            ReminderScheduler.schedulePeriodicMonitor(context, true)
        }
    }
}
