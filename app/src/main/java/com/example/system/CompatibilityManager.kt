package com.example.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File

enum class CompatibilityState { AVAILABLE, NOT_DETECTED, PERMISSION_NEEDED, ACTIVE }

data class CompatibilityItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val state: CompatibilityState,
    val setupSteps: String,
    val isOptional: Boolean = true
)

data class SystemCapabilitySnapshot(
    val overlayGranted: Boolean,
    val notificationGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val suBinaryFound: Boolean,
    val magiskInstalled: Boolean,
    val kernelSuInstalled: Boolean,
    val kernelSuNextInstalled: Boolean,
    val apatchInstalled: Boolean,
    val shizukuInstalled: Boolean,
    val activeModeLabel: String,
    val items: List<CompatibilityItem>
)

/**
 * Modular, read-only compatibility inspector for standard Android permissions,
 * optional Shizuku, and optional Root managers (Magisk, KernelSU/Next, APatch).
 *
 * Security principle: Never silently executes privileged shell commands or attempts
 * to bypass Android audio routing protections or anti-cheat mechanisms.
 */
object CompatibilityManager {
    private val SU_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/vendor/bin/su",
        "/su/bin/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su"
    )

    private const val PKG_SHIZUKU = "moe.shizuku.privileged.api"
    private const val PKG_MAGISK = "com.topjohnwu.magisk"
    private const val PKG_KERNELSU = "me.weishu.kernelsu"
    private const val PKG_KERNELSU_NEXT = "com.rifsxd.ksunext"
    private const val PKG_APATCH = "me.bmax.apatch"

    fun canDrawOverlays(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openTelegramCommunity(context: Context, url: String = "https://t.me/Brain_Checker") {
        val tgIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage("org.telegram.messenger")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(tgIntent) }
            .onFailure { runCatching { context.startActivity(fallbackIntent) } }
    }

    fun openYouTubeChannel(context: Context, url: String = "https://www.youtube.com/@brain_checkerBD") {
        val ytIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(ytIntent) }
            .onFailure { runCatching { context.startActivity(fallbackIntent) } }
    }

    fun openFacebookCommunity(context: Context, url: String = "https://www.facebook.com/share/g/1KamZ4zNFc/") {
        val fbIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage("com.facebook.katana")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fbIntent) }
            .onFailure { runCatching { context.startActivity(fallbackIntent) } }
    }

    fun openExternalUrl(context: Context, url: String) {
        val normalized = if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
            url
        } else {
            "https://$url"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun inspect(context: Context): SystemCapabilitySnapshot {
        val overlay = canDrawOverlays(context)
        val notif = hasNotificationPermission(context)
        val battery = isIgnoringBatteryOptimizations(context)
        val suBinary = SU_PATHS.any { runCatching { File(it).exists() }.getOrDefault(false) }
        val magisk = isPackageInstalled(context, PKG_MAGISK)
        val ksu = isPackageInstalled(context, PKG_KERNELSU)
        val ksuNext = isPackageInstalled(context, PKG_KERNELSU_NEXT)
        val apatch = isPackageInstalled(context, PKG_APATCH)
        val shizuku = isPackageInstalled(context, PKG_SHIZUKU)

        val activeMode = when {
            suBinary && (magisk || ksu || ksuNext || apatch) -> "Standard Safe Mode (Root Detected)"
            shizuku -> "Standard Safe Mode (Shizuku Available)"
            else -> "Standard Android Mode"
        }

        val items = listOf(
            CompatibilityItem(
                id = "standard",
                title = "Standard Android Mode",
                subtitle = "Zero-root safe playback using Android media APIs & SAF",
                state = CompatibilityState.ACTIVE,
                setupSteps = "Always enabled as the safe fallback. Uses Storage Access Framework for audio/ZIP import and Photo Picker for voice thumbnails.",
                isOptional = false
            ),
            CompatibilityItem(
                id = "overlay",
                title = "Display Over Other Apps",
                subtitle = if (overlay) "Permission granted for floating popup" else "Required only to show the floating bubble outside the app",
                state = if (overlay) CompatibilityState.ACTIVE else CompatibilityState.PERMISSION_NEEDED,
                setupSteps = "Tap 'Grant Overlay' and enable Mojib Voice under Display Over Other Apps in system settings.",
                isOptional = true
            ),
            CompatibilityItem(
                id = "notifications",
                title = "Playback Notifications",
                subtitle = if (notif) "Persistent playback controls enabled" else "Grant to display Play/Pause/Stop controls in status bar",
                state = if (notif) CompatibilityState.ACTIVE else CompatibilityState.PERMISSION_NEEDED,
                setupSteps = "Allow notifications when prompted or enable them in Android App Settings for Mojib Voice.",
                isOptional = true
            ),
            CompatibilityItem(
                id = "battery",
                title = "Battery Optimization",
                subtitle = if (battery) "Unrestricted background playback allowed" else "System may pause background popup under heavy battery saving",
                state = if (battery) CompatibilityState.ACTIVE else CompatibilityState.PERMISSION_NEEDED,
                setupSteps = "Select 'Unrestricted' in battery settings if Android kills the floating popup while multitasking.",
                isOptional = true
            ),
            CompatibilityItem(
                id = "shizuku",
                title = "Shizuku Mode",
                subtitle = if (shizuku) "Shizuku app detected on device" else "Shizuku package not installed",
                state = if (shizuku) CompatibilityState.AVAILABLE else CompatibilityState.NOT_DETECTED,
                setupSteps = "Install and start Shizuku via Wireless Debugging or ADB. Mojib Voice never executes silent privileged commands and always falls back safely to Standard Mode."
            ),
            CompatibilityItem(
                id = "magisk",
                title = "Magisk Root",
                subtitle = when {
                    magisk && suBinary -> "Magisk Manager & su path detected"
                    magisk -> "Magisk Manager installed (no su path visible)"
                    else -> "Not detected on this device"
                },
                state = if (magisk || suBinary) CompatibilityState.AVAILABLE else CompatibilityState.NOT_DETECTED,
                setupSteps = "Read-only detection only. Root access is strictly optional and does not guarantee injecting audio into every app's microphone stream."
            ),
            CompatibilityItem(
                id = "kernelsu",
                title = "KernelSU / KernelSU Next",
                subtitle = when {
                    ksuNext -> "KernelSU Next manager detected"
                    ksu -> "KernelSU manager detected"
                    else -> "Not detected on this device"
                },
                state = if (ksu || ksuNext) CompatibilityState.AVAILABLE else CompatibilityState.NOT_DETECTED,
                setupSteps = "If you use KernelSU or KernelSU Next, grant permissions manually only for modules you trust. Standard Mode handles all voice playback cleanly."
            ),
            CompatibilityItem(
                id = "apatch",
                title = "APatch Root",
                subtitle = if (apatch) "APatch Manager detected" else "Not detected on this device",
                state = if (apatch) CompatibilityState.AVAILABLE else CompatibilityState.NOT_DETECTED,
                setupSteps = "Read-only detection. Mojib Voice runs in safe fallback mode without modifying system partitions or other apps."
            )
        )

        return SystemCapabilitySnapshot(
            overlayGranted = overlay,
            notificationGranted = notif,
            batteryUnrestricted = battery,
            suBinaryFound = suBinary,
            magiskInstalled = magisk,
            kernelSuInstalled = ksu,
            kernelSuNextInstalled = ksuNext,
            apatchInstalled = apatch,
            shizukuInstalled = shizuku,
            activeModeLabel = activeMode,
            items = items
        )
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }
}
