package com.example.system

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val title: String,
    val notes: String,
    val downloadUrl: String,
    val forceUpdate: Boolean
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data object NoServerConfigured : UpdateCheckState
    data class UpToDate(val currentVersionName: String) : UpdateCheckState
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

/**
 * Real online HTTPS update checker backed by OkHttp and a developer-hosted JSON manifest
 * (such as `update.json` in GitHub raw content or any custom HTTPS endpoint).
 *
 * Google Play compliance: never uses REQUEST_INSTALL_PACKAGES — opens `download_url`
 * externally via ACTION_VIEW.
 */
object AppUpdateChecker {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun check(serverUrl: String): UpdateCheckState = withContext(Dispatchers.IO) {
        val trimmed = serverUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext UpdateCheckState.NoServerConfigured
        }
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext UpdateCheckState.Error("Server URL must start with https://")
        }

        try {
            val sep = if (trimmed.contains("?")) "&" else "?"
            val cacheBusted = "$trimmed${sep}t=${System.currentTimeMillis()}"
            val request = Request.Builder()
                .url(cacheBusted)
                .header("Cache-Control", "no-cache")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckState.Error("Server returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty().trim()
                if (body.isEmpty()) {
                    return@withContext UpdateCheckState.Error("Empty response from update server")
                }

                val json = JSONObject(body)
                val latestCode = json.optInt("latest_version_code", BuildConfig.VERSION_CODE)
                val latestName = json.optString("latest_version_name", BuildConfig.VERSION_NAME)
                    .ifBlank { latestCode.toString() }
                val title = json.optString("update_title", "New Update Available")
                    .ifBlank { "New Update Available" }
                val notes = json.optString("update_notes", "A newer version of Mojib Voice is ready to download.")
                val downloadUrl = json.optString("download_url", "https://t.me/Brain_Checker")
                    .ifBlank { "https://t.me/Brain_Checker" }
                val forceUpdate = json.optBoolean("force_update", false)

                val info = AppUpdateInfo(
                    latestVersionCode = latestCode,
                    latestVersionName = latestName,
                    title = title,
                    notes = notes,
                    downloadUrl = downloadUrl,
                    forceUpdate = forceUpdate
                )

                val hasNewerCode = latestCode > BuildConfig.VERSION_CODE
                val hasNewerName = !hasNewerCode && latestCode == BuildConfig.VERSION_CODE &&
                    isNewerVersionName(latestName, BuildConfig.VERSION_NAME)

                if (hasNewerCode || hasNewerName) {
                    UpdateCheckState.UpdateAvailable(info)
                } else {
                    UpdateCheckState.UpToDate(BuildConfig.VERSION_NAME)
                }
            }
        } catch (e: Exception) {
            UpdateCheckState.Error(e.message ?: "Unable to reach update server")
        }
    }

    private fun isNewerVersionName(remote: String, current: String): Boolean {
        val r = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val c = current.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(r.size, c.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv > cv) return true
            if (rv < cv) return false
        }
        return false
    }
}
