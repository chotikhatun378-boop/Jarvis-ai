package com.example.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.text.TextUtils
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.data.DeviceTelemetry
import com.example.data.InstalledAppInfo

private const val ALERTS_CHANNEL_ID = "jarvis_alerts_channel"

class DeviceController(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val devicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val adminComponent = ComponentName(context, JarvisDeviceAdminReceiver::class.java)

    private var flashlightOn = false

    fun readTelemetry(): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        val network = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(network)
        val isOnline = caps != null &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val networkType = when {
            !isOnline -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Online"
        }

        val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

        return DeviceTelemetry(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            batteryTempC = tempTenths / 10f,
            networkType = networkType,
            isOnline = isOnline,
            mediaVolume = currentVol,
            maxMediaVolume = maxVol,
            flashlightOn = flashlightOn
        )
    }

    fun setFlashlight(enabled: Boolean): Result<Boolean> {
        return try {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Result.failure(IllegalStateException("No flashlight available on this device."))
            cameraManager.setTorchMode(cameraId, enabled)
            flashlightOn = enabled
            Result.success(enabled)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun setMediaVolume(value: Int): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val clamped = value.coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
        return clamped
    }

    fun adjustMediaVolume(delta: Int): Int {
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return setMediaVolume(cur + delta)
    }

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return resolveList
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                InstalledAppInfo(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchAppByPackage(packageName: String): Result<Unit> {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return Result.failure(IllegalStateException("App cannot be launched."))
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchAppByName(query: String): Result<String> {
        val clean = query.trim().lowercase()
        val match = getInstalledLaunchableApps().firstOrNull {
            it.label.lowercase() == clean || it.label.lowercase().contains(clean) || it.packageName.lowercase().contains(clean)
        } ?: return Result.failure(IllegalStateException("Could not find an installed app matching \"$query\"."))
        return launchAppByPackage(match.packageName).map { match.label }
    }

    fun openCameraApp(): Result<Unit> = startSafeIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

    fun openSystemSettings(action: String = Settings.ACTION_SETTINGS): Result<Unit> =
        startSafeIntent(Intent(action))

    fun openWebsite(url: String): Result<Unit> {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return startSafeIntent(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
    }

    fun webSearch(query: String): Result<Unit> {
        val encoded = Uri.encode(query.trim())
        return openWebsite("https://www.google.com/search?q=$encoded")
    }

    fun setAlarm(hour: Int, minute: Int, message: String = "Jarvis Alarm"): Result<Unit> {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        return startSafeIntent(intent)
    }

    fun setTimer(seconds: Int, message: String = "Jarvis Timer"): Result<Unit> {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        return startSafeIntent(intent)
    }

    fun openDialer(phoneNumber: String): Result<Unit> {
        val clean = phoneNumber.filter { it.isDigit() || it == '+' }
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Please enter a valid phone number."))
        return startSafeIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    }

    fun composeSms(phoneNumber: String, message: String): Result<Unit> {
        val clean = phoneNumber.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
            putExtra("sms_body", message)
        }
        return startSafeIntent(intent)
    }

    fun shareText(text: String, title: String = "Share from Jarvis AI"): Result<Unit> {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun showNotification(title: String, body: String): Result<Unit> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm.createNotificationChannel(
                    NotificationChannel(
                        ALERTS_CHANNEL_ID,
                        context.getString(R.string.alerts_channel_name),
                        NotificationManager.IMPORTANCE_DEFAULT
                    )
                )
            }
            val notif = NotificationCompat.Builder(context, ALERTS_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), notif)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isDeviceAdminActive(): Boolean = devicePolicyManager.isAdminActive(adminComponent)

    fun buildDeviceAdminRequestIntent(): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_description)
            )
        }

    fun lockScreenNow(): Result<Unit> {
        return when {
            isDeviceAdminActive() -> {
                try {
                    devicePolicyManager.lockNow()
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            JarvisAccessibilityService.isConnected.value -> {
                if (JarvisAccessibilityService.performLockScreen()) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Enable Jarvis Screen Lock in Device Admin to lock your phone."))
                }
            }
            else -> Result.failure(
                IllegalStateException("Device Admin permission required. Activate Jarvis Screen Lock first.")
            )
        }
    }

    fun isAccessibilityEnabled(): Boolean {
        if (JarvisAccessibilityService.isConnected.value) return true
        val expected = "${context.packageName}/${JarvisAccessibilityService::class.java.name}"
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    fun isNotificationListenerEnabled(): Boolean {
        if (JarvisNotificationListenerService.isConnected.value) return true
        val listeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return listeners.contains(context.packageName)
    }

    private fun startSafeIntent(intent: Intent): Result<Unit> {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
