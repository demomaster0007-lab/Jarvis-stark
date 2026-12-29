package com.example.engine

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.provider.Settings

data class FreeformLaunchReport(
    val launched: Boolean,
    val usedFreeform: Boolean,
    val message: String
)

object FreeformWindowHelper {

    fun isFreeformSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val hasFeature = context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT
        )
        val devFreeform = runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
        return hasFeature || devFreeform
    }

    /**
     * Attempts to launch an installed Android application in a real Android freeform floating
     * window using ActivityOptions.setLaunchBounds (API 24+). Falls back cleanly to a normal
     * launch with an honest explanation when the device/ROM or target app restricts freeform.
     */
    fun launchAppFloatingOrFallback(
        context: Context,
        packageName: String,
        appLabel: String,
        offsetIndex: Int = 0
    ): FreeformLaunchReport {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return FreeformLaunchReport(
                launched = false,
                usedFreeform = false,
                message = "$appLabel cannot be launched directly."
            )

        val freeformAvailable = isFreeformSupported(context)
        if (freeformAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val dm = context.resources.displayMetrics
            val w = (dm.widthPixels * 0.52f).toInt().coerceAtLeast(420)
            val h = (dm.heightPixels * 0.72f).toInt().coerceAtLeast(360)
            val shift = (offsetIndex % 4) * 48
            val left = ((dm.widthPixels - w) / 4 + shift).coerceAtLeast(16)
            val top = ((dm.heightPixels - h) / 6 + shift).coerceAtLeast(24)
            val bounds = Rect(left, top, (left + w).coerceAtMost(dm.widthPixels), (top + h).coerceAtMost(dm.heightPixels))

            val startedFreeform = runCatching {
                val options = ActivityOptions.makeBasic()
                options.setLaunchBounds(bounds)
                // Use official WINDOWING_MODE_FREEFORM (5) via hidden-safe reflective setter only when available
                runCatching {
                    val m = ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                    m.invoke(options, 5)
                }
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                )
                context.startActivity(launchIntent, options.toBundle())
                true
            }.getOrDefault(false)

            if (startedFreeform) {
                return FreeformLaunchReport(
                    launched = true,
                    usedFreeform = true,
                    message = "Requested freeform floating window for $appLabel (exact framing depends on app & ROM policy)."
                )
            }
        }

        // Honest fallback: standard Android activity launch
        val startedNormal = runCatching {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)

        return if (startedNormal) {
            val reason = if (!freeformAvailable) {
                "Device freeform windows are disabled (enable in Android Developer Options for true floating Android apps)."
            } else {
                "$appLabel restricted freeform mode."
            }
            FreeformLaunchReport(
                launched = true,
                usedFreeform = false,
                message = "Opened $appLabel normally. $reason"
            )
        } else {
            FreeformLaunchReport(
                launched = false,
                usedFreeform = false,
                message = "Failed to launch $appLabel."
            )
        }
    }
}
