package com.xelilovth.nota.data.usage

import android.content.Context
import android.util.Log
import com.xelilovth.nota.BuildConfig
import com.xelilovth.nota.data.web.NotaWebApi
import com.xelilovth.nota.di.IoDispatcher
import com.xelilovth.nota.domain.model.AppUpdate
import com.xelilovth.nota.domain.model.AppVersions
import com.xelilovth.nota.domain.repository.SettingsRepository
import com.xelilovth.nota.domain.repository.UsageRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Anonymous usage ping for the "monthly active users" number on the Nota website.
 *
 * Once per UTC day, when the app is opened, it POSTs `{"id": <random install ID>, "v": <app version>}`.
 * Nothing else is sent (no library, tracks, account or device data). The response carries the latest
 * release, which drives the "update available" row in Settings. Turning the setting off stops all of it.
 */
@Singleton
class UsageRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    private val settingsRepository: SettingsRepository,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : UsageRepository {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val inFlight = AtomicBoolean(false)

    private val _availableUpdate = MutableStateFlow(storedUpdate())
    override val availableUpdate: StateFlow<AppUpdate?> = _availableUpdate.asStateFlow()

    override fun onAppOpened() {
        if (!settingsRepository.settings.value.usageStatsEnabled) return
        val today = LocalDate.now(ZoneOffset.UTC).toString()
        if (prefs.getString(KEY_LAST_PING_DAY, null) == today) return
        if (!inFlight.compareAndSet(false, true)) return
        scope.launch {
            try {
                val latest = sendPing(installId())
                prefs.edit().putString(KEY_LAST_PING_DAY, today).apply()
                if (latest != null && BuildConfig.UPDATE_CHECK_ENABLED) {
                    prefs.edit()
                        .putString(KEY_LATEST_VERSION, latest.version)
                        .putString(KEY_LATEST_URL, latest.downloadUrl)
                        .apply()
                    _availableUpdate.value = latest.takeIf { isNewerThanInstalled(it) }
                }
            } catch (e: Exception) {
                Log.d(TAG, "usage ping failed: ${e.message}")
            } finally {
                inFlight.set(false)
            }
        }
    }

    private fun sendPing(id: String): AppUpdate? {
        val body = JSONObject().put("id", id).put("v", BuildConfig.VERSION_NAME).toString()
        val connection = (URL(NotaWebApi.PING_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "Nota/${BuildConfig.VERSION_NAME}")
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val latest = JSONObject(text).optJSONObject("latest") ?: return null
            val version = latest.optString("version").trim()
            val url = latest.optString("url").trim()
            if (version.isEmpty() || !isTrustedDownloadUrl(url)) return null
            return AppUpdate(version = version, downloadUrl = url)
        } finally {
            connection.disconnect()
        }
    }

    private fun installId(): String {
        prefs.getString(KEY_INSTALL_ID, null)?.let { return it }
        val id = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_INSTALL_ID, id).apply()
        return id
    }

    private fun storedUpdate(): AppUpdate? {
        // F-Droid builds are signed by F-Droid, so our GitHub APKs would not install over them.
        if (!BuildConfig.UPDATE_CHECK_ENABLED) return null
        val version = prefs.getString(KEY_LATEST_VERSION, null) ?: return null
        val url = prefs.getString(KEY_LATEST_URL, null) ?: return null
        return AppUpdate(version, url).takeIf { isNewerThanInstalled(it) && isTrustedDownloadUrl(url) }
    }

    private fun isNewerThanInstalled(update: AppUpdate): Boolean =
        AppVersions.isNewer(update.version, BuildConfig.VERSION_NAME)

    private fun isTrustedDownloadUrl(url: String): Boolean =
        TRUSTED_URL_PREFIXES.any { url.startsWith(it) }

    private companion object {
        const val TAG = "NotaUsage"
        const val TIMEOUT_MS = 10_000
        const val PREFS_NAME = "nota_usage"
        const val KEY_INSTALL_ID = "install_id"
        const val KEY_LAST_PING_DAY = "last_ping_day"
        const val KEY_LATEST_VERSION = "latest_version"
        const val KEY_LATEST_URL = "latest_url"
        val TRUSTED_URL_PREFIXES = listOf(
            "https://github.com/XelilovTh/Nota/releases/",
            "${NotaWebApi.BASE_URL}/",
        )
    }
}
