package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.JarvisPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles device boot and app replacement recovery while respecting Android 14/15+ restrictions:
 * Android API 34+ prohibits launching a microphone foreground service directly from BOOT_COMPLETED,
 * so on API 34+ we surface a clean one-tap notification to re-arm standby immediately.
 */
class UltronBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = JarvisPreferences(context.applicationContext).current()
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                if (!settings.wakeWordEnabled || !hasMic ||
                    settings.wakeListeningMode == "MANUAL_PRIVACY" || settings.wakePrivacyMuted
                ) {
                    return@launch
                }

                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    runCatching { JarvisAssistantService.start(context.applicationContext) }
                        .onFailure { postResumeNotification(context.applicationContext) }
                } else {
                    // Android 14/15+: microphone FGS cannot be launched directly from BOOT_COMPLETED.
                    postResumeNotification(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postResumeNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                JarvisAssistantService.CHANNEL_ID,
                context.getString(R.string.assistant_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.assistant_channel_desc)
            }
            nm.createNotificationChannel(ch)
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            4049,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_AUTO_ARM_WAKE, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, JarvisAssistantService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ultron_notification)
            .setContentTitle(context.getString(R.string.boot_resume_title))
            .setContentText(context.getString(R.string.boot_resume_text))
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching { nm.notify(BOOT_NOTIF_ID, notification) }
    }

    companion object {
        const val BOOT_NOTIF_ID = 4049
        const val EXTRA_AUTO_ARM_WAKE = "extra_auto_arm_wake"
    }
}
