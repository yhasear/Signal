package com.yasir.signal.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.yasir.signal.MainActivity
import com.yasir.signal.R
import com.yasir.signal.data.local.SignalPreferences
import com.yasir.signal.ui.home.buildDynamicGreeting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MorningAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = SignalPreferences(context).prefsFlow.first()
                showMorningNotification(context, prefs.greeting)
                // Re-schedule for tomorrow
                MorningAlarmScheduler.scheduleDaily(
                    context = context,
                    hour = prefs.wakeHour,
                    minute = prefs.wakeMinute,
                    enabled = prefs.morningAlarmEnabled
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showMorningNotification(context: Context, savedName: String) {
        val channelId = "signal_morning_brief_v2"
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        val channel = NotificationChannel(
            channelId,
            "Morning Brief",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Daily distraction-free morning briefing"
            setSound(soundUri, audioAttributes)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(buildDynamicGreeting(savedName))
            .setContentText("Your curated morning signal and daily rituals are ready.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        NotificationManagerCompat.from(context).notify(2027, notification)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = SignalPreferences(context).prefsFlow.first()
                MorningAlarmScheduler.scheduleDaily(
                    context = context,
                    hour = prefs.wakeHour,
                    minute = prefs.wakeMinute,
                    enabled = prefs.morningAlarmEnabled
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
