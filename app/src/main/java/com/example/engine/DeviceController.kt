package com.example.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class DeviceTelemetry(
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val chargingSource: String = "Unknown",
    val batteryTempC: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val batteryHealth: String = "Good",
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val storageTotalGb: Double = 0.0,
    val storageAvailableGb: Double = 0.0,
    val ramTotalGb: Double = 0.0,
    val ramAvailableGb: Double = 0.0,
    val isOnline: Boolean = false,
    val networkType: String = "Offline",
    val wifiEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val hasFlashlight: Boolean = false,
    val flashlightOn: Boolean = false,
    val mediaVolume: Int = 0,
    val mediaVolumeMax: Int = 15,
    val ringVolume: Int = 0,
    val ringVolumeMax: Int = 7,
    val alarmVolume: Int = 0,
    val alarmVolumeMax: Int = 7,
    val screenBrightness: Int = 128,
    val canWriteSettings: Boolean = false,
    val hasMicPermission: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasBluetoothPermission: Boolean = false,
    val hasNotificationListener: Boolean = false,
    val locationSummary: String = "Permission not granted",
    val pitchDegrees: Int = 0,
    val rollDegrees: Int = 0,
    val orientationLabel: String = "Portrait",
    val isBatteryOptimizationIgnored: Boolean = false,
    val isShizukuInstalled: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val canDrawOverlays: Boolean = false
)

class DeviceController(private val context: Context) : SensorEventListener {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var flashlightCameraId: String? = null
    private var isTorchOn: Boolean = false

    private val _telemetry = MutableStateFlow(DeviceTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    init {
        flashlightCameraId = runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
        runCatching {
            cameraManager?.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == flashlightCameraId) {
                        isTorchOn = enabled
                        _telemetry.value = _telemetry.value.copy(flashlightOn = enabled)
                    }
                }
            }, null)
        }
        refresh()
    }

    fun startSensors() {
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stopSensors() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val pitch = Math.toDegrees(atan2(-x.toDouble(), sqrt((y * y + z * z).toDouble()))).roundToInt()
            val roll = Math.toDegrees(atan2(y.toDouble(), z.toDouble())).roundToInt()
            val label = when {
                kotlin.math.abs(x) > kotlin.math.abs(y) + 2f -> "Landscape"
                kotlin.math.abs(z) > 8.5f -> "Flat"
                else -> "Portrait"
            }
            _telemetry.value = _telemetry.value.copy(
                pitchDegrees = pitch,
                rollDegrees = roll,
                orientationLabel = label
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun refresh(): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Power"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> if (charging) "Charging" else "Battery"
        }
        val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val health = when (batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Normal"
        }

        // Real storage
        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageGb = (statFs.blockCountLong * statFs.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val availStorageGb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)

        // Real RAM
        val memInfo = ActivityManager.MemoryInfo()
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        activityManager?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val availRamGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)

        // Real network & Wi-Fi
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = cm?.activeNetwork
        val caps = if (activeNet != null) cm.getNetworkCapabilities(activeNet) else null
        val isOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val netType = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiEnabled = runCatching { wifiMgr?.isWifiEnabled == true }.getOrDefault(false)

        // Bluetooth
        val btMgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btEnabled = runCatching { btMgr?.adapter?.isEnabled == true }.getOrDefault(false)

        // Volumes
        val mediaVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        val mediaMax = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
        val ringVol = audioManager?.getStreamVolume(AudioManager.STREAM_RING) ?: 0
        val ringMax = audioManager?.getStreamMaxVolume(AudioManager.STREAM_RING) ?: 7
        val alarmVol = audioManager?.getStreamVolume(AudioManager.STREAM_ALARM) ?: 0
        val alarmMax = audioManager?.getStreamMaxVolume(AudioManager.STREAM_ALARM) ?: 7

        // Brightness
        val brightness = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)
        val canWrite = Settings.System.canWrite(context)

        // Permissions
        val hasMic = isGranted(Manifest.permission.RECORD_AUDIO)
        val hasCam = isGranted(Manifest.permission.CAMERA)
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(Manifest.permission.POST_NOTIFICATIONS)
        } else true
        val hasLoc = isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        val hasBt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isGranted(Manifest.permission.BLUETOOTH_CONNECT)
        } else true
        val hasNotifListener = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)

        val locationSummary = if (hasLoc) {
            readLastCoarseLocation()
        } else {
            "Permission not granted"
        }

        val powerMgr = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val batteryIgnored = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { powerMgr?.isIgnoringBatteryOptimizations(context.packageName) == true }.getOrDefault(false)
        } else true
        val shizukuInstalled = runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
        val a11yEnabled = com.example.service.UltronAccessibilityService.isConnected.value
        val canDrawOverlays = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        } else true

        val current = _telemetry.value
        val updated = current.copy(
            batteryPercent = batteryPct,
            isCharging = charging,
            chargingSource = source,
            batteryTempC = tempC,
            batteryVoltageMv = voltageMv,
            batteryHealth = health,
            storageTotalGb = totalStorageGb,
            storageAvailableGb = availStorageGb,
            ramTotalGb = totalRamGb,
            ramAvailableGb = availRamGb,
            isOnline = isOnline,
            networkType = netType,
            wifiEnabled = wifiEnabled,
            bluetoothEnabled = btEnabled,
            hasFlashlight = flashlightCameraId != null,
            flashlightOn = isTorchOn,
            mediaVolume = mediaVol,
            mediaVolumeMax = mediaMax,
            ringVolume = ringVol,
            ringVolumeMax = ringMax,
            alarmVolume = alarmVol,
            alarmVolumeMax = alarmMax,
            screenBrightness = brightness,
            canWriteSettings = canWrite,
            hasMicPermission = hasMic,
            hasCameraPermission = hasCam,
            hasNotificationPermission = hasNotif,
            hasLocationPermission = hasLoc,
            hasBluetoothPermission = hasBt,
            hasNotificationListener = hasNotifListener,
            locationSummary = locationSummary,
            isBatteryOptimizationIgnored = batteryIgnored,
            isShizukuInstalled = shizukuInstalled,
            isAccessibilityEnabled = a11yEnabled,
            canDrawOverlays = canDrawOverlays
        )
        _telemetry.value = updated
        return updated
    }

    @SuppressLint("MissingPermission")
    private fun readLastCoarseLocation(): String {
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            if (loc != null) {
                "%.4f, %.4f".format(loc.latitude, loc.longitude)
            } else {
                "No cached fix yet"
            }
        }.getOrElse { "Unavailable" }
    }

    @SuppressLint("MissingPermission")
    fun getLastCoordinates(): Pair<Double, Double>? {
        if (!isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)) return null
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            loc?.let { it.latitude to it.longitude }
        }.getOrNull()
    }

    fun setFlashlight(enabled: Boolean): Boolean {
        val id = flashlightCameraId ?: return false
        return runCatching {
            cameraManager?.setTorchMode(id, enabled)
            isTorchOn = enabled
            _telemetry.value = _telemetry.value.copy(flashlightOn = enabled)
            true
        }.getOrDefault(false)
    }

    fun setFlashlightVerified(enabled: Boolean): Pair<Boolean, String> {
        val id = flashlightCameraId ?: return false to "fail: no flashlight hardware"
        return runCatching {
            cameraManager?.setTorchMode(id, enabled)
            isTorchOn = enabled
            _telemetry.value = _telemetry.value.copy(flashlightOn = enabled)
            val confirmed = _telemetry.value.flashlightOn == enabled
            if (confirmed) true to (if (enabled) "Torch on" else "Torch off")
            else false to "fail: torch state mismatch"
        }.getOrElse { e ->
            false to "fail: ${e.localizedMessage ?: "torch mode rejected"}"
        }
    }

    fun toggleFlashlight(): Boolean = setFlashlight(!isTorchOn)

    fun setStreamVolume(streamType: Int, value: Int) {
        runCatching {
            val max = audioManager?.getStreamMaxVolume(streamType) ?: return
            audioManager.setStreamVolume(streamType, value.coerceIn(0, max), 0)
            refresh()
        }
    }

    fun adjustMediaVolume(command: String): String {
        val am = audioManager ?: return "Audio service unavailable"
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val next = when (command.uppercase()) {
            "UP" -> (current + (max / 5).coerceAtLeast(2)).coerceAtMost(max)
            "DOWN" -> (current - (max / 5).coerceAtLeast(2)).coerceAtLeast(0)
            "MUTE" -> 0
            "MAX" -> max
            else -> {
                val pct = command.filter { it.isDigit() }.toIntOrNull()
                if (pct != null) ((pct.coerceIn(0, 100) / 100f) * max).roundToInt() else current
            }
        }
        am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        val readBack = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        refresh()
        val pctOut = ((readBack.toFloat() / max) * 100).roundToInt()
        return "Volume $pctOut% ($readBack/$max)"
    }

    fun setScreenBrightness(value: Int): Boolean {
        if (!Settings.System.canWrite(context)) return false
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value.coerceIn(10, 255)
            )
            _telemetry.value = _telemetry.value.copy(screenBrightness = value.coerceIn(10, 255))
            true
        }.getOrDefault(false)
    }

    fun vibratePulse(durationMs: Long = 140L) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(durationMs)
                }
            }
        }
    }

    fun buildTelemetrySummaryForAi(): String {
        val t = refresh()
        return buildString {
            appendLine("Device: ${t.deviceModel} | ${t.androidVersion}")
            appendLine("Battery: ${if (t.batteryPercent >= 0) "${t.batteryPercent}%" else "Unavailable"} (${if (t.isCharging) "Charging via ${t.chargingSource}" else "Discharging"}, ${t.batteryTempC}C, health ${t.batteryHealth})")
            appendLine("Storage: %.1f GB free of %.1f GB".format(t.storageAvailableGb, t.storageTotalGb))
            appendLine("RAM: %.1f GB free of %.1f GB".format(t.ramAvailableGb, t.ramTotalGb))
            appendLine("Network: ${t.networkType} (online=${t.isOnline}, wifi=${t.wifiEnabled}, bluetooth=${t.bluetoothEnabled})")
            appendLine("Flashlight: ${if (t.flashlightOn) "ON" else "OFF"} (available=${t.hasFlashlight})")
            appendLine("Volume: Media ${t.mediaVolume}/${t.mediaVolumeMax}, Ring ${t.ringVolume}/${t.ringVolumeMax}")
            appendLine("Location: ${t.locationSummary}")
            appendLine("Permissions: Mic=${t.hasMicPermission}, Cam=${t.hasCameraPermission}, NotifListener=${t.hasNotificationListener}, WriteSettings=${t.canWriteSettings}")
        }
    }

    fun copyToClipboard(label: String, text: String): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return false
            cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
            true
        }.getOrDefault(false)
    }

    fun readClipboardText(): String {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return ""
            val clip = cm.primaryClip ?: return ""
            if (clip.itemCount > 0) clip.getItemAt(0).coerceToText(context)?.toString().orEmpty() else ""
        }.getOrDefault("")
    }

    fun dispatchMediaCommand(command: String): Boolean {
        val am = audioManager ?: return false
        val keyCode = when (command.uppercase()) {
            "PLAY_PAUSE", "PLAY", "PAUSE" -> android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            "NEXT" -> android.view.KeyEvent.KEYCODE_MEDIA_NEXT
            "PREVIOUS", "PREV" -> android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "STOP" -> android.view.KeyEvent.KEYCODE_MEDIA_STOP
            else -> return false
        }
        return runCatching {
            val now = android.os.SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, keyCode, 0))
            true
        }.getOrDefault(false)
    }

    fun adjustScreenBrightness(command: String): Pair<Boolean, String> {
        if (!Settings.System.canWrite(context)) {
            return false to "Modify System Settings permission is required to adjust brightness."
        }
        val current = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(_telemetry.value.screenBrightness)
        val target = computeTargetBrightness(current, command)
            ?: return false to "Could not interpret brightness level \"$command\"."
        val wrote = setScreenBrightness(target)
        if (!wrote) return false to "Failed to apply screen brightness."
        val verified = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(target)
        val pct = ((verified / 255f) * 100f).roundToInt().coerceIn(4, 100)
        return true to "Screen brightness set to $pct% ($verified/255)."
    }

    fun openWifiQuickPanel(): Boolean {
        return runCatching {
            val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_WIFI
            } else {
                Settings.ACTION_WIFI_SETTINGS
            }
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        fun computeTargetBrightness(current: Int, command: String): Int? {
            val clean = command.trim().uppercase()
            return when {
                clean == "UP" || clean == "INCREASE" || clean == "HIGHER" || clean == "BRIGHTER" ->
                    (current + 45).coerceIn(15, 255)
                clean == "DOWN" || clean == "DECREASE" || clean == "LOWER" || clean == "DIM" ->
                    (current - 45).coerceIn(15, 255)
                clean == "MAX" || clean == "FULL" -> 255
                clean == "MIN" || clean == "LOW" -> 25
                clean == "HALF" || clean == "MEDIUM" -> 128
                "%" in command -> {
                    val pct = command.filter { it.isDigit() }.toIntOrNull()?.coerceIn(4, 100) ?: return null
                    ((pct / 100f) * 255f).roundToInt().coerceIn(10, 255)
                }
                else -> {
                    val num = command.filter { it.isDigit() }.toIntOrNull() ?: return null
                    if (num <= 100 && !clean.contains("/255")) {
                        ((num.coerceIn(4, 100) / 100f) * 255f).roundToInt().coerceIn(10, 255)
                    } else {
                        num.coerceIn(10, 255)
                    }
                }
            }
        }
    }
}
