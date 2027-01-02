package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val RECORD_TAG = "UltronScreenRecordSvc"
private const val RECORD_CHANNEL_ID = "ultron_screen_record"
private const val RECORD_NOTIF_ID = 4401

/**
 * Play-compliant screen recording foreground service.
 * Strictly requires explicit user MediaProjection consent result passed from Activity UI,
 * displays a visible ongoing notification with Stop button, and saves MP4 inside app movies dir.
 */
class UltronScreenRecordService : Service() {
    private var mediaProjection: MediaProjection? = null
    private var mediaRecorder: MediaRecorder? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var currentOutputFile: File? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRecordingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val dataIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode != Activity.RESULT_OK || dataIntent == null) {
                    _statusMessage.value = "Screen recording consent required."
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundSafe(buildNotification())
                startRecording(resultCode, dataIntent)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundSafe(notification: Notification) {
        ensureChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                RECORD_NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(RECORD_NOTIF_ID, notification)
        }
    }

    private fun startRecording(resultCode: Int, data: Intent) {
        runCatching {
            val mgr = getSystemService(MediaProjectionManager::class.java)
            val projection = mgr?.getMediaProjection(resultCode, data)
                ?: error("MediaProjection unavailable")
            mediaProjection = projection

            val metrics = resources.displayMetrics
            val width = (metrics.widthPixels / 2) * 2
            val height = (metrics.heightPixels / 2) * 2
            val dpi = metrics.densityDpi

            val outDir = getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES) ?: filesDir
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(outDir, "ultron_rec_$stamp.mp4")
            currentOutputFile = outFile

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(outFile.absolutePath)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoSize(width.coerceAtLeast(320), height.coerceAtLeast(240))
                setVideoFrameRate(30)
                setVideoEncodingBitRate(4_000_000)
                prepare()
            }
            mediaRecorder = recorder

            virtualDisplay = projection.createVirtualDisplay(
                "UltronScreenCapture",
                width.coerceAtLeast(320),
                height.coerceAtLeast(240),
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null
            )
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopRecordingAndSelf()
                }
            }, null)

            recorder.start()
            _isRecording.value = true
            _lastSavedPath.value = outFile.absolutePath
            _statusMessage.value = "Recording screen to ${outFile.name}"
        }.onFailure { err ->
            Log.e(RECORD_TAG, "Failed to start screen recording", err)
            _statusMessage.value = "Recording failed: ${err.localizedMessage ?: "unknown error"}"
            stopRecordingAndSelf()
        }
    }

    private fun stopRecordingAndSelf() {
        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { mediaProjection?.stop() }
        mediaProjection = null

        if (_isRecording.value) {
            _statusMessage.value = currentOutputFile?.let { "Saved: ${it.name}" } ?: "Recording stopped"
        }
        _isRecording.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopRecordingAndSelf()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm?.getNotificationChannel(RECORD_CHANNEL_ID) == null) {
                nm?.createNotificationChannel(
                    NotificationChannel(
                        RECORD_CHANNEL_ID,
                        getString(R.string.screen_record_channel_name),
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = getString(R.string.screen_record_channel_desc)
                    }
                )
            }
        }
    }

    private fun buildNotification(): Notification {
        ensureChannel()
        val stopIntent = Intent(this, UltronScreenRecordService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            301,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, RECORD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ultron_tile)
            .setContentTitle(getString(R.string.screen_record_notif_title))
            .setContentText(getString(R.string.screen_record_notif_text))
            .setOngoing(true)
            .addAction(0, getString(R.string.action_stop_service), stopPending)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.action.SCREEN_RECORD_START"
        const val ACTION_STOP = "com.example.action.SCREEN_RECORD_STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private val _isRecording = MutableStateFlow(false)
        val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

        private val _lastSavedPath = MutableStateFlow<String?>(null)
        val lastSavedPath: StateFlow<String?> = _lastSavedPath.asStateFlow()

        private val _statusMessage = MutableStateFlow("Idle")
        val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

        fun start(context: Context, resultCode: Int, resultData: Intent) {
            val intent = Intent(context, UltronScreenRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, UltronScreenRecordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
