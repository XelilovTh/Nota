package com.xelilovth.nota.data.feedback

import android.os.Build
import android.util.Log
import com.xelilovth.nota.BuildConfig
import com.xelilovth.nota.data.web.NotaWebApi
import com.xelilovth.nota.di.IoDispatcher
import com.xelilovth.nota.domain.repository.FeedbackCategory
import com.xelilovth.nota.domain.repository.FeedbackRepository
import com.xelilovth.nota.domain.repository.FeedbackResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts feedback to the website, which forwards it to the developer's Telegram bot. The bot token
 * lives only on the server. Besides what the user typed, the app version, Android version and
 * device model are attached (the dialog says so).
 */
@Singleton
class FeedbackRepositoryImpl @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : FeedbackRepository {
    override suspend fun send(category: FeedbackCategory, message: String, contact: String): FeedbackResult =
        withContext(ioDispatcher) {
            val body = JSONObject()
                .put("category", category.apiValue)
                .put("message", message.trim().take(MAX_MESSAGE_LENGTH))
                .put("contact", contact.trim().take(MAX_CONTACT_LENGTH))
                .put("source", "app")
                .put(
                    "app",
                    JSONObject()
                        .put("version", BuildConfig.VERSION_NAME)
                        .put("android", Build.VERSION.RELEASE)
                        .put("device", "${Build.MANUFACTURER} ${Build.MODEL}".trim()),
                )
                .toString()
            try {
                val connection = (URL(NotaWebApi.FEEDBACK_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", "Nota/${BuildConfig.VERSION_NAME}")
                }
                try {
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    when (connection.responseCode) {
                        in 200..299 -> FeedbackResult.SENT
                        429 -> FeedbackResult.RATE_LIMITED
                        else -> FeedbackResult.FAILED
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                Log.d(TAG, "feedback send failed: ${e.message}")
                FeedbackResult.FAILED
            }
        }

    companion object {
        private const val TAG = "NotaFeedback"
        private const val TIMEOUT_MS = 15_000
        const val MAX_MESSAGE_LENGTH = 2000
        const val MAX_CONTACT_LENGTH = 120
    }
}
