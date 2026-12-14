package com.xelilovth.nota.data.lyrics

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.MimeTypeMap
import com.xelilovth.nota.di.IoDispatcher
import com.xelilovth.nota.domain.model.LyricLine
import com.xelilovth.nota.domain.model.LyricWord
import com.xelilovth.nota.domain.model.LyricsSource
import com.xelilovth.nota.domain.model.LyricsSyncType
import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.domain.model.TrackLyrics
import com.xelilovth.nota.domain.repository.LyricsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class LyricsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LyricsRepository {
    private data class CachedLyrics(val value: TrackLyrics?, val savedAtMs: Long)

    private sealed interface DiskCacheEntry {
        data object Deleted : DiskCacheEntry
        data class Found(val lyrics: TrackLyrics) : DiskCacheEntry
    }

    private val cache = ConcurrentHashMap<Long, CachedLyrics>()
    private val cacheDir by lazy { File(context.filesDir, LYRICS_CACHE_DIR) }
    private val offsetsPrefs by lazy {
        context.getSharedPreferences(OFFSETS_PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val translationMutex = Mutex()
    private val lastRemoteTranslateAtMs = AtomicLong(0L)
    private val inFlightTranslations = ConcurrentHashMap<String, CompletableDeferred<TrackLyrics?>>()

    override suspend fun getLyrics(track: Track): TrackLyrics? = withContext(ioDispatcher) {
        val cached = cache[track.id]
        val now = System.currentTimeMillis()
        val cacheTtl = if (cached?.value == null) MISS_CACHE_TTL_MS else CACHE_TTL_MS
        if (cached != null && now - cached.savedAtMs < cacheTtl) return@withContext cached.value

        when (val diskCached = readDiskCache(track.id)) {
            DiskCacheEntry.Deleted -> {
                cache[track.id] = CachedLyrics(null, now)
                return@withContext null
            }
            is DiskCacheEntry.Found -> {
                cache[track.id] = CachedLyrics(diskCached.lyrics, now)
                return@withContext diskCached.lyrics
            }
            null -> Unit
        }

        val result = fetchOnlineLyricsInternal(track)
        if (result != null) {
            writeDiskCache(track.id, result)
        }
        cache[track.id] = CachedLyrics(result, now)
        result
    }

    override suspend fun fetchOnlineLyrics(track: Track): TrackLyrics? = withContext(ioDispatcher) {
        cache.remove(track.id)
        runCatching { File(cacheDir, "${track.id}.json").delete() }
        val result = fetchOnlineLyricsInternal(track)
        if (result != null) {
            writeDiskCache(track.id, result)
        }
        cache[track.id] = CachedLyrics(result, System.currentTimeMillis())
        result
    }

    private suspend fun fetchOnlineLyricsInternal(track: Track): TrackLyrics? {
        val cleanTrack = normalizedSearchTrack(track)
        val candidates = if (cleanTrack != track) listOf(cleanTrack, track) else listOf(track)
        var plainFallback: TrackLyrics? = null

        for (candidate in candidates) {
            val betterLyrics = try {
                fetchFromBetterLyrics(candidate)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (betterLyrics != null) {
                if (betterLyrics.instrumental || betterLyrics.syncType != LyricsSyncType.PLAIN) {
                    return betterLyrics
                }
                if (plainFallback == null) plainFallback = betterLyrics
            }

            val lrclib = try {
                fetchFromLrclib(candidate)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (lrclib != null) {
                if (lrclib.instrumental || lrclib.syncType != LyricsSyncType.PLAIN) {
                    return lrclib
                }
                if (plainFallback == null) plainFallback = lrclib
            }
        }

        return plainFallback ?: candidates.firstNotNullOfOrNull { candidate ->
            try {
                fetchFromLyricsOvh(candidate)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun normalizedSearchTrack(track: Track): Track {
        val cleanAlbum = if (
            track.album.equals("Online", ignoreCase = true) ||
            track.album.equals("Unknown album", ignoreCase = true)
        ) {
            ""
        } else {
            track.album
        }
        val cleanArtist = track.artist
            .replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
            .trim()
        var cleanTitle = track.title
            .replace(
                Regex(
                    "\\s*[\\(\\[]\\s*(?:official\\s*(?:music\\s*)?(?:video|audio|lyric(?:s)?)|lyric(?:s)?\\s*video|music\\s*from[^\\)\\]]*|sped\\s*up|slowed[^\\)\\]]*|audio|hd|4k)\\s*[\\)\\]]",
                    RegexOption.IGNORE_CASE,
                ),
                "",
            )
            .replace(Regex("\\s+"), " ")
            .trim()
        val dashIdx = cleanTitle.indexOf(" - ")
        if (dashIdx > 0 && dashIdx < cleanTitle.length - 3) {
            val left = cleanTitle.substring(0, dashIdx).trim()
            val right = cleanTitle.substring(dashIdx + 3).trim()
            if (cleanArtist.contains(left, ignoreCase = true) || left.contains(cleanArtist, ignoreCase = true)) {
                cleanTitle = right
            }
        }
        return track.copy(
            title = cleanTitle.ifBlank { track.title },
            artist = cleanArtist.ifBlank { track.artist },
            album = cleanAlbum,
        )
    }

    override suspend fun importLocalLyrics(track: Track, uriString: String): TrackLyrics? =
        withContext(ioDispatcher) {
            val rawText = runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriString))
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@withContext null

            val parsed = LyricsParser.buildTrackLyrics(
                plainLyrics = rawText,
                syncedLyrics = rawText,
                lyricsFile = rawText,
                hasWordSync = rawText.contains("lines:") && rawText.contains("words:"),
                durationMs = track.durationMs,
                source = LyricsSource.LOCAL_FILE,
            ) ?: return@withContext null

            writeDiskCache(track.id, parsed)
            cache[track.id] = CachedLyrics(parsed, System.currentTimeMillis())
            parsed
        }

    override suspend fun generateLyricsWithGemini(track: Track, apiKey: String): TrackLyrics? =
        withContext(ioDispatcher) {
            val text = requestGeminiLrc(track, apiKey) ?: return@withContext null
            storeGeneratedLyrics(track, text, LyricsSource.GEMINI)
        }

    override suspend fun generateLyricsWithGroq(track: Track, apiKey: String): TrackLyrics? =
        withContext(ioDispatcher) {
            val json = requestGroqTranscription(track, apiKey) ?: return@withContext null
            val enhancedLrc = buildEnhancedLrcFromWhisperJson(json) ?: return@withContext null
            storeGeneratedLyrics(track, enhancedLrc, LyricsSource.GROQ)
        }

    /**
     * Hybrid (Nota for Windows): Gemini writes the text, Groq Whisper gives the word timings; both run in parallel.
     * When too little of the Gemini text is found in the audio, the Whisper result is used, then the Gemini one.
     */
    override suspend fun generateLyricsHybrid(track: Track, geminiApiKey: String, groqApiKey: String): TrackLyrics? =
        withContext(ioDispatcher) {
            val (geminiText, whisperJson) = coroutineScope {
                val gemini = async { requestGeminiLrc(track, geminiApiKey) }
                val whisper = async { requestGroqTranscription(track, groqApiKey) }
                gemini.await() to whisper.await()
            }
            if (geminiText != null && isInstrumentalMarker(geminiText)) {
                return@withContext storeGeneratedLyrics(track, geminiText, LyricsSource.GEMINI)
            }
            val words = whisperJson?.let(::whisperWords).orEmpty()
            if (geminiText != null && words.isNotEmpty()) {
                val aligned = WhisperAlignment.align(WhisperAlignment.lrcWordLines(geminiText), words)
                if (aligned.isReliable) {
                    storeGeneratedLyrics(track, aligned.lrc, LyricsSource.HYBRID)?.let { return@withContext it }
                }
            }
            whisperJson?.let(::buildEnhancedLrcFromWhisperJson)
                ?.let { storeGeneratedLyrics(track, it, LyricsSource.GROQ) }
                ?.let { return@withContext it }
            geminiText?.let { storeGeneratedLyrics(track, it, LyricsSource.GEMINI) }
        }

    /** Cleaned Enhanced LRC from Gemini, or "INSTRUMENTAL"; null when the request failed. */
    private suspend fun requestGeminiLrc(track: Track, apiKey: String): String? {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) return null

        val (audioBytes, mimeType) = readAudioForTranscription(track, MAX_GEMINI_INLINE_BYTES)
            ?: return null

        val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val prompt = "Transcribe the sung lyrics of \"${track.title}\" by ${track.artist} into line-by-line Enhanced LRC."
        val requestBody = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", GEMINI_SYSTEM_INSTRUCTION)),
                ),
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put(
                            "parts",
                            JSONArray()
                                .put(
                                    JSONObject().apply {
                                        put(
                                            "inline_data",
                                            JSONObject().apply {
                                                put("mime_type", mimeType)
                                                put("data", base64Audio)
                                            },
                                        )
                                    },
                                )
                                .put(
                                    JSONObject().apply {
                                        put("text", prompt)
                                    },
                                ),
                        )
                    },
                ),
            )
            put(
                "generationConfig",
                JSONObject().put(
                    "thinkingConfig",
                    JSONObject().put("thinkingLevel", "low"),
                ),
            )
        }

        val responseJson = postGeminiWithModelChain(trimmedKey, requestBody) ?: return null

        val parts = responseJson
            .optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return null
        val rawText = buildString {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                append(part.optString("text"))
            }
        }.trim().takeIf { it.isNotBlank() } ?: return null

        return normalizeLrcOutput(rawText).takeIf { it.isNotBlank() }
    }

    private fun requestGroqTranscription(track: Track, apiKey: String): JSONObject? {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) return null
        val (audioBytes, mimeType) = readAudioForTranscription(track, MAX_GROQ_INLINE_BYTES) ?: return null
        return try {
            postGroqTranscription(
                apiKey = trimmedKey,
                audioBytes = audioBytes,
                fileName = "audio.${extensionForMimeType(mimeType)}",
                mimeType = mimeType,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun whisperWords(json: JSONObject): List<WhisperAlignment.TimedWord> {
        val words = json.optJSONArray("words") ?: return emptyList()
        return buildList {
            for (i in 0 until words.length()) {
                val obj = words.optJSONObject(i) ?: continue
                val text = obj.optString("word").trim()
                val start = obj.optDouble("start", Double.NaN)
                if (text.isBlank() || start.isNaN()) continue
                add(WhisperAlignment.TimedWord(text, start, obj.optDouble("end", start)))
            }
        }
    }

    private fun isInstrumentalMarker(text: String): Boolean =
        text.equals("[INSTRUMENTAL]", ignoreCase = true) || text.equals("INSTRUMENTAL", ignoreCase = true)

    /** Parses AI output, caches it and (unless instrumental) exports the .lrc file. */
    private fun storeGeneratedLyrics(track: Track, cleaned: String, source: LyricsSource): TrackLyrics? {
        val parsed = if (isInstrumentalMarker(cleaned)) {
            TrackLyrics(
                lines = emptyList(),
                source = source,
                syncType = LyricsSyncType.PLAIN,
                instrumental = true,
            )
        } else {
            val lrcLines = LyricsParser.fromLrc(cleaned, track.durationMs)
            if (lrcLines.isNotEmpty()) {
                TrackLyrics(
                    lines = lrcLines,
                    source = source,
                    syncType = if (lrcLines.any { it.words.isNotEmpty() }) {
                        LyricsSyncType.WORD
                    } else {
                        LyricsSyncType.LINE
                    },
                )
            } else {
                LyricsParser.fromPlain(cleaned).takeIf { it.isNotEmpty() }?.let { plainLines ->
                    TrackLyrics(
                        lines = plainLines,
                        source = source,
                        syncType = LyricsSyncType.PLAIN,
                    )
                }
            }
        } ?: return null

        writeDiskCache(track.id, parsed)
        if (!parsed.instrumental) {
            saveGeminiLrcFile(track, cleaned)
        }
        cache[track.id] = CachedLyrics(parsed, System.currentTimeMillis())
        return parsed
    }

    override suspend fun translateLyrics(
        track: Track,
        lyrics: TrackLyrics,
        apiKey: String,
        targetLanguage: String,
    ): TrackLyrics? = withContext(ioDispatcher) {
        if (lyrics.lines.isEmpty()) return@withContext null

        resolveCachedTranslation(lyrics, targetLanguage)?.let { cached ->
            cache[track.id] = CachedLyrics(cached, System.currentTimeMillis())
            return@withContext cached
        }

        val flightKey = "${track.id}:$targetLanguage"
        val newDeferred = CompletableDeferred<TrackLyrics?>()
        val existingDeferred = inFlightTranslations.putIfAbsent(flightKey, newDeferred)
        if (existingDeferred != null) {
            return@withContext existingDeferred.await()
        }

        try {
            val result = translationMutex.withLock {
                val latestLyrics = cache[track.id]?.value ?: lyrics
                resolveCachedTranslation(latestLyrics, targetLanguage)?.let { cached ->
                    return@withLock cached
                }

                enforceTranslationThrottle()

                val translationsByIndex = translateWithOnlineFallbacks(latestLyrics, targetLanguage)

                if (translationsByIndex.isNullOrEmpty()) {
                    return@withLock null
                }

                val updatedLines = latestLyrics.lines.mapIndexed { index, line ->
                    val translation = translationsByIndex[index]
                    if (translation != null) {
                        line.copy(
                            translatedText = translation,
                            translations = line.translations + (targetLanguage to translation),
                        )
                    } else {
                        line
                    }
                }
                val updated = latestLyrics.copy(lines = updatedLines, translatedLanguage = targetLanguage)
                writeDiskCache(track.id, updated)
                cache[track.id] = CachedLyrics(updated, System.currentTimeMillis())
                updated
            }
            newDeferred.complete(result)
            result
        } catch (cancelled: CancellationException) {
            newDeferred.cancel(cancelled)
            throw cancelled
        } catch (t: Throwable) {
            newDeferred.complete(null)
            throw t
        } finally {
            inFlightTranslations.remove(flightKey, newDeferred)
        }
    }

    private fun resolveCachedTranslation(lyrics: TrackLyrics, targetLanguage: String): TrackLyrics? {
        val hasMatch = lyrics.lines.any { !it.translations[targetLanguage].isNullOrBlank() } ||
            (lyrics.translatedLanguage == targetLanguage && lyrics.lines.any { !it.translatedText.isNullOrBlank() })
        if (!hasMatch) return null
        val cachedLines = lyrics.lines.map { line ->
            val cachedText = line.translations[targetLanguage]
                ?: line.translatedText.takeIf { lyrics.translatedLanguage == targetLanguage }
            val merged = if (cachedText != null) line.translations + (targetLanguage to cachedText) else line.translations
            line.copy(translatedText = cachedText, translations = merged)
        }
        return lyrics.copy(lines = cachedLines, translatedLanguage = targetLanguage)
    }

    private suspend fun enforceTranslationThrottle() {
        val now = System.currentTimeMillis()
        val elapsed = now - lastRemoteTranslateAtMs.get()
        if (elapsed in 0 until TRANSLATION_MIN_INTERVAL_MS) {
            delay(TRANSLATION_MIN_INTERVAL_MS - elapsed)
        }
        lastRemoteTranslateAtMs.set(System.currentTimeMillis())
    }

    private suspend fun translateWithOnlineFallbacks(
        lyrics: TrackLyrics,
        targetLanguage: String,
    ): Map<Int, String>? {
        val targetCode = toIsoLanguageCode(targetLanguage)
        val indexedNonBlank = lyrics.lines.mapIndexedNotNull { index, line ->
            line.text.trim().takeIf { it.isNotBlank() }?.let { index to it }
        }
        if (indexedNonBlank.isEmpty()) return null

        val chunks = mutableListOf<List<Pair<Int, String>>>()
        var currentChunk = mutableListOf<Pair<Int, String>>()
        var currentLength = 0
        for (entry in indexedNonBlank) {
            val lineLen = entry.second.length + 1
            if (currentChunk.isNotEmpty() && currentLength + lineLen > TRANSLATION_CHUNK_MAX_CHARS) {
                chunks.add(currentChunk)
                currentChunk = mutableListOf()
                currentLength = 0
            }
            currentChunk.add(entry)
            currentLength += lineLen
        }
        if (currentChunk.isNotEmpty()) chunks.add(currentChunk)

        val result = mutableMapOf<Int, String>()
        for ((chunkIndex, chunk) in chunks.withIndex()) {
            if (chunkIndex > 0) delay(TRANSLATION_CHUNK_DELAY_MS)
            val translatedChunk = translateChunkWithFallbacks(chunk.map { it.second }, targetCode)
            if (translatedChunk != null && translatedChunk.size == chunk.size) {
                chunk.forEachIndexed { idx, (lineIndex, _) ->
                    val translated = translatedChunk[idx].trim()
                    if (translated.isNotBlank()) {
                        result[lineIndex] = translated
                    }
                }
            } else {
                for ((itemIdx, pair) in chunk.withIndex()) {
                    if (itemIdx > 0) delay(TRANSLATION_SINGLE_LINE_DELAY_MS)
                    val single = translateSingleWithFallbacks(pair.second, targetCode)
                    if (!single.isNullOrBlank()) {
                        result[pair.first] = single.trim()
                    }
                }
            }
        }
        return result.takeIf { it.isNotEmpty() }
    }

    private fun translateChunkWithFallbacks(lines: List<String>, targetCode: String): List<String>? {
        val joined = lines.joinToString("\n")
        val gtx = translateViaGoogleGtx(joined, targetCode)?.split('\n')
        if (gtx != null && gtx.size == lines.size) return gtx

        val lingva = translateViaLingva(joined, targetCode)?.split('\n')
        if (lingva != null && lingva.size == lines.size) return lingva

        return null
    }

    private fun translateSingleWithFallbacks(text: String, targetCode: String): String? {
        return translateViaGoogleGtx(text, targetCode)
            ?: translateViaLingva(text, targetCode)
            ?: translateViaMyMemory(text, targetCode)
    }

    private fun translateViaGoogleGtx(text: String, targetCode: String): String? {
        val uri = Uri.parse("https://translate.googleapis.com/translate_a/single").buildUpon()
            .appendQueryParameter("client", "gtx")
            .appendQueryParameter("sl", "auto")
            .appendQueryParameter("tl", targetCode)
            .appendQueryParameter("dt", "t")
            .appendQueryParameter("q", text)
            .build()
        val array = try {
            requestArray(uri.toString())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: return null
        val segments = array.optJSONArray(0) ?: return null
        val builder = StringBuilder()
        for (i in 0 until segments.length()) {
            val part = segments.optJSONArray(i)?.optString(0) ?: continue
            builder.append(part)
        }
        return builder.toString().trim().takeIf { it.isNotBlank() }
    }

    private fun translateViaLingva(text: String, targetCode: String): String? {
        val encodedText = Uri.encode(text)
        for (baseUrl in LINGVA_INSTANCES) {
            val url = "$baseUrl/api/v1/auto/$targetCode/$encodedText"
            val json = try {
                requestJson(url)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            } ?: continue
            val translated = json.optString("translation").trim()
            if (translated.isNotBlank()) return translated
        }
        return null
    }

    private fun translateViaMyMemory(text: String, targetCode: String): String? {
        val sourceCode = detectSourceLangCode(text, targetCode)
        val uri = Uri.parse("https://api.mymemory.translated.net/get").buildUpon()
            .appendQueryParameter("q", text)
            .appendQueryParameter("langpair", "$sourceCode|$targetCode")
            .build()
        val json = try {
            requestJson(uri.toString())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: return null
        val responseData = json.optJSONObject("responseData") ?: return null
        val translated = responseData.optString("translatedText").trim()
        return translated.takeIf { it.isNotBlank() }
    }

    private fun toIsoLanguageCode(language: String): String = when (language.trim().lowercase()) {
        "english", "en" -> "en"
        "russian", "ru" -> "ru"
        "azerbaijani", "az" -> "az"
        "turkish", "tr" -> "tr"
        else -> "az"
    }

    private fun detectSourceLangCode(text: String, targetCode: String): String {
        if (text.any { it in '\u0400'..'\u04FF' }) return "ru"
        if (text.any { it == 'ə' || it == 'Ə' }) return "az"
        if (text.any { it in "ğĞşŞıİöÖüÜçÇ" }) {
            return if (targetCode == "tr") "az" else "tr"
        }
        return if (targetCode == "en") "az" else "en"
    }

    override suspend fun deleteLyrics(trackId: Long) {
        withContext(ioDispatcher) {
            cache.remove(trackId)
            runCatching {
                if (!cacheDir.exists()) cacheDir.mkdirs()
                File(cacheDir, "$trackId.json").writeText(
                    JSONObject().put("deleted", true).toString(),
                    Charsets.UTF_8,
                )
            }
        }
    }

    override suspend fun getSyncOffsetMs(trackId: Long): Long = withContext(ioDispatcher) {
        offsetsPrefs.getLong(trackId.toString(), 0L)
    }

    override suspend fun setSyncOffsetMs(trackId: Long, offsetMs: Long) {
        withContext(ioDispatcher) {
            offsetsPrefs.edit().putLong(trackId.toString(), offsetMs).apply()
        }
    }

    private fun readDiskCache(trackId: Long): DiskCacheEntry? {
        val file = File(cacheDir, "$trackId.json")
        if (!file.isFile) return null
        return runCatching {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            if (json.optBoolean("deleted", false)) {
                DiskCacheEntry.Deleted
            } else {
                deserializeLyrics(json)?.let { DiskCacheEntry.Found(it) }
            }
        }.getOrNull()
    }

    private fun writeDiskCache(trackId: Long, lyrics: TrackLyrics) {
        runCatching {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            File(cacheDir, "$trackId.json").writeText(
                serializeLyrics(lyrics).toString(),
                Charsets.UTF_8,
            )
        }
    }

    private fun serializeLyrics(lyrics: TrackLyrics): JSONObject = JSONObject().apply {
        put("source", lyrics.source.name)
        put("syncType", lyrics.syncType.name)
        put("instrumental", lyrics.instrumental)
        if (!lyrics.translatedLanguage.isNullOrBlank()) {
            put("translatedLanguage", lyrics.translatedLanguage)
        }
        put(
            "lines",
            JSONArray().apply {
                lyrics.lines.forEach { line ->
                    put(
                        JSONObject().apply {
                            put("text", line.text)
                            if (line.startMs != null) put("startMs", line.startMs)
                            if (line.endMs != null) put("endMs", line.endMs)
                            if (!line.translatedText.isNullOrBlank()) {
                                put("translatedText", line.translatedText)
                            }
                            if (line.translations.isNotEmpty()) {
                                put(
                                    "translations",
                                    JSONObject().apply {
                                        line.translations.forEach { (lang, value) ->
                                            if (value.isNotBlank()) put(lang, value)
                                        }
                                    },
                                )
                            }
                            put(
                                "words",
                                JSONArray().apply {
                                    line.words.forEach { word ->
                                        put(
                                            JSONObject().apply {
                                                put("text", word.text)
                                                put("startMs", word.startMs)
                                                if (word.endMs != null) put("endMs", word.endMs)
                                            },
                                        )
                                    }
                                },
                            )
                        },
                    )
                }
            },
        )
    }

    private fun deserializeLyrics(json: JSONObject): TrackLyrics? {
        val source = LyricsSource.valueOf(json.getString("source"))
        val syncType = LyricsSyncType.valueOf(json.getString("syncType"))
        val instrumental = json.optBoolean("instrumental", false)
        val translatedLanguage = json.optString("translatedLanguage").takeUnless { it.isBlank() }
        val linesArray = json.optJSONArray("lines") ?: JSONArray()
        val lines = (0 until linesArray.length()).mapNotNull { lineIndex ->
            val lineObj = linesArray.optJSONObject(lineIndex) ?: return@mapNotNull null
            val text = lineObj.optString("text")
            if (text.isBlank()) return@mapNotNull null
            val startMs = if (lineObj.has("startMs") && !lineObj.isNull("startMs")) {
                lineObj.getLong("startMs")
            } else {
                null
            }
            val endMs = if (lineObj.has("endMs") && !lineObj.isNull("endMs")) {
                lineObj.getLong("endMs")
            } else {
                null
            }
            val wordsArray = lineObj.optJSONArray("words") ?: JSONArray()
            val words = (0 until wordsArray.length()).mapNotNull { wordIndex ->
                val wordObj = wordsArray.optJSONObject(wordIndex) ?: return@mapNotNull null
                val wordText = wordObj.optString("text")
                if (!wordObj.has("startMs") || wordObj.isNull("startMs")) return@mapNotNull null
                val wordStartMs = wordObj.getLong("startMs")
                val wordEndMs = if (wordObj.has("endMs") && !wordObj.isNull("endMs")) {
                    wordObj.getLong("endMs")
                } else {
                    null
                }
                LyricWord(text = wordText, startMs = wordStartMs, endMs = wordEndMs)
            }
            val translatedText = lineObj.optString("translatedText").takeUnless { it.isBlank() }
            val translationsMap = mutableMapOf<String, String>()
            lineObj.optJSONObject("translations")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val lang = keys.next()
                    val value = obj.optString(lang).takeUnless { it.isBlank() }
                    if (value != null) translationsMap[lang] = value
                }
            }
            if (translatedLanguage != null && translatedText != null && !translationsMap.containsKey(translatedLanguage)) {
                translationsMap[translatedLanguage] = translatedText
            }
            if (words.isEmpty()) {
                LyricsParser.parseInlineWordLine(text, startMs, endMs)?.let { repaired ->
                    return@mapNotNull repaired.copy(
                        translatedText = translatedText,
                        translations = translationsMap,
                    )
                }
            }
            LyricLine(
                text = text,
                startMs = startMs,
                endMs = endMs,
                words = words,
                translatedText = translatedText,
                translations = translationsMap,
            )
        }
        if (!instrumental && lines.isEmpty()) return null
        val resolvedSyncType = if (lines.any { it.words.isNotEmpty() }) {
            LyricsSyncType.WORD
        } else {
            syncType
        }
        return TrackLyrics(
            lines = lines,
            source = source,
            syncType = resolvedSyncType,
            instrumental = instrumental,
            translatedLanguage = translatedLanguage,
        )
    }

    private fun fetchFromBetterLyrics(track: Track): TrackLyrics? {
        if (track.title.isBlank() || track.artist.isBlank()) return null
        val durationSeconds = (track.durationMs / 1_000L).toInt().takeIf { it in 1..3_600 }
        val uri = Uri.parse("https://lyrics-api.boidu.dev/getLyrics").buildUpon()
            .appendQueryParameter("s", track.title)
            .appendQueryParameter("a", track.artist)
            .apply {
                durationSeconds?.let { appendQueryParameter("d", it.toString()) }
                track.album.takeIf {
                    it.isNotBlank() &&
                        !it.equals("Unknown album", true) &&
                        !it.equals("Online", true)
                }?.let { appendQueryParameter("al", it) }
            }
            .build()
        val json = requestJson(uri.toString()) ?: return null
        if (json.optBoolean("error")) return null
        if (json.optBoolean("instrumental")) {
            return TrackLyrics(emptyList(), LyricsSource.BETTER_LYRICS, LyricsSyncType.PLAIN, instrumental = true)
        }
        val ttml = json.optString("ttml").takeUnless { it == "null" || it.isBlank() } ?: return null
        return LyricsParser.fromTtml(ttml, track.durationMs)
    }

    private fun fetchFromLrclib(track: Track): TrackLyrics? {
        if (track.title.isBlank() || track.artist.isBlank()) return null
        val durationSeconds = (track.durationMs / 1_000L).toInt().takeIf { it in 1..3_600 }
        val getUri = Uri.parse("https://lrclib.net/api/get").buildUpon()
            .appendQueryParameter("track_name", track.title)
            .appendQueryParameter("artist_name", track.artist)
            .apply {
                track.album.takeIf {
                    it.isNotBlank() &&
                        !it.equals("Unknown album", true) &&
                        !it.equals("Online", true)
                }?.let { appendQueryParameter("album_name", it) }
                durationSeconds?.let { appendQueryParameter("duration", it.toString()) }
            }
            .build()
        var plainFallback: TrackLyrics? = null
        val exact = requestJson(getUri.toString())
        if (exact != null) {
            val exactLyrics = parseLrclibRecord(exact, track)
            if (exactLyrics?.instrumental == true) return exactLyrics
            if (exactLyrics != null) {
                if (exactLyrics.syncType != LyricsSyncType.PLAIN) return exactLyrics
                plainFallback = exactLyrics
            }
        }

        val searchUri = Uri.parse("https://lrclib.net/api/search").buildUpon()
            .appendQueryParameter("track_name", track.title)
            .appendQueryParameter("artist_name", track.artist)
            .apply {
                track.album.takeIf {
                    it.isNotBlank() &&
                        !it.equals("Unknown album", true) &&
                        !it.equals("Online", true)
                }?.let { appendQueryParameter("album_name", it) }
            }
            .build()
        val candidates = requestArray(searchUri.toString()) ?: return plainFallback
        val targetDuration = durationSeconds ?: 0
        val ranked = (0 until candidates.length()).mapNotNull { index ->
            candidates.optJSONObject(index)?.let { candidate ->
                val score = LyricsParser.matchScore(
                    title = candidate.optString("trackName"),
                    artist = candidate.optString("artistName"),
                    album = candidate.optString("albumName"),
                    durationSeconds = candidate.optInt("duration"),
                    targetTitle = track.title,
                    targetArtist = track.artist,
                    targetAlbum = track.album,
                    targetDurationSeconds = targetDuration,
                )
                score to candidate
            }
        }.filter { it.first >= MIN_MATCH_SCORE }
            .sortedByDescending { it.first }

        var searchPlainFallback: TrackLyrics? = null
        for ((_, candidate) in ranked) {
            val candidateLyrics = parseLrclibRecord(candidate, track) ?: continue
            if (candidateLyrics.instrumental) return candidateLyrics
            if (candidateLyrics.syncType != LyricsSyncType.PLAIN) return candidateLyrics
            if (searchPlainFallback == null) searchPlainFallback = candidateLyrics
        }
        return searchPlainFallback ?: plainFallback
    }

    private fun parseLrclibRecord(json: JSONObject, track: Track): TrackLyrics? {
        if (json.optBoolean("instrumental")) {
            return TrackLyrics(emptyList(), LyricsSource.LRCLIB, LyricsSyncType.PLAIN, instrumental = true)
        }
        return LyricsParser.buildTrackLyrics(
            plainLyrics = json.optString("plainLyrics").takeUnless { it == "null" || it.isBlank() },
            syncedLyrics = json.optString("syncedLyrics").takeUnless { it == "null" || it.isBlank() },
            lyricsFile = json.optString("lyricsfile").takeUnless { it == "null" || it.isBlank() },
            hasWordSync = json.optBoolean("hasWordSync"),
            durationMs = track.durationMs,
            source = LyricsSource.LRCLIB,
        )
    }

    private fun fetchFromLyricsOvh(track: Track): TrackLyrics? {
        val artist = Uri.encode(track.artist)
        val title = Uri.encode(track.title)
        val response = requestJson("https://api.lyrics.ovh/v1/$artist/$title") ?: return null
        val lyrics = response.optString("lyrics").takeUnless { it == "null" || it.isBlank() } ?: return null
        val lines = LyricsParser.fromPlain(lyrics)
        return lines.takeIf { it.isNotEmpty() }?.let {
            TrackLyrics(it, LyricsSource.LYRICS_OVH, LyricsSyncType.PLAIN)
        }
    }

    private fun stripMarkdownFences(text: String): String {
        val lines = text.lines()
        val withoutStart = if (lines.firstOrNull()?.trim()?.startsWith("```") == true) {
            lines.drop(1)
        } else {
            lines
        }
        val withoutEnd = if (withoutStart.lastOrNull()?.trim() == "```") {
            withoutStart.dropLast(1)
        } else {
            withoutStart
        }
        return withoutEnd.joinToString("\n")
    }

    /**
     * Tries each model in [GEMINI_MODELS] in order (same chain as Nota for Windows).
     * 503/429/500 and network errors are retried once after a short pause, then the next model is tried;
     * 404 (model retired) moves straight to the next model; 400/401/403 stop the chain because the key or request is wrong.
     */
    private suspend fun postGeminiWithModelChain(apiKey: String, body: JSONObject): JSONObject? {
        val payload = body.toString()
        for (model in GEMINI_MODELS) {
            for (attempt in 0 until GEMINI_ATTEMPTS_PER_MODEL) {
                val result = try {
                    postGemini(model, apiKey, payload)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: IOException) {
                    GeminiResult.Retry
                }
                when (result) {
                    is GeminiResult.Success -> return result.json
                    GeminiResult.Fatal -> return null
                    GeminiResult.NextModel -> break
                    GeminiResult.Retry -> if (attempt == 0) delay(GEMINI_RETRY_DELAY_MS)
                }
            }
        }
        return null
    }

    private sealed interface GeminiResult {
        data class Success(val json: JSONObject) : GeminiResult
        data object Retry : GeminiResult
        data object NextModel : GeminiResult
        data object Fatal : GeminiResult
    }

    private fun postGemini(model: String, apiKey: String, payload: String): GeminiResult {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = GEMINI_CONNECT_TIMEOUT_MS
            readTimeout = GEMINI_READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        return try {
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(payload)
            }
            when (val status = connection.responseCode) {
                in 200..299 -> {
                    val responseText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    runCatching { JSONObject(responseText) }.getOrNull()
                        ?.let { GeminiResult.Success(it) }
                        ?: GeminiResult.Retry
                }
                429, 500, 503 -> GeminiResult.Retry
                HttpURLConnection.HTTP_NOT_FOUND -> GeminiResult.NextModel
                else -> if (status in 400..499) GeminiResult.Fatal else GeminiResult.Retry
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun requestJson(url: String): JSONObject? {
        val response = request(url) ?: return null
        return runCatching { JSONObject(response) }.getOrNull()
    }

    private fun requestArray(url: String): JSONArray? {
        val response = request(url) ?: return null
        return runCatching { JSONArray(response) }.getOrNull()
    }

    private fun request(url: String): String? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (status == 429) return null
            if (status !in 200..299) throw IOException("Lyrics service returned HTTP $status")
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun saveGeminiLrcFile(track: Track, lrcContent: String) {
        val fileName = "${buildLrcBaseName(track)}.lrc"
        runCatching {
            val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
            val lrcDir = File(baseDir, GEMINI_LYRICS_DIR)
            if (!lrcDir.exists()) lrcDir.mkdirs()
            File(lrcDir, fileName).writeText(lrcContent, Charsets.UTF_8)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
                val selectionArgs = arrayOf("$PUBLIC_LYRICS_RELATIVE_PATH%", fileName)
                resolver.delete(collection, selection, selectionArgs)

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, PUBLIC_LYRICS_RELATIVE_PATH)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(collection, values) ?: return@runCatching
                try {
                    resolver.openOutputStream(itemUri)?.use { output ->
                        output.write(lrcContent.toByteArray(Charsets.UTF_8))
                    } ?: throw IOException("Failed to open MediaStore output stream")
                    val doneValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(itemUri, doneValues, null, null)
                } catch (t: Throwable) {
                    resolver.delete(itemUri, null, null)
                    throw t
                }
            }
        }
    }

    private fun buildLrcBaseName(track: Track): String {
        val safeArtist = sanitizeFileName(track.artist)
        val safeTitle = sanitizeFileName(track.title)
        val combined = listOf(safeArtist, safeTitle).filter { it.isNotBlank() }.joinToString(" - ")
        return combined.ifBlank { "track_${track.id}" }.take(80)
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").replace(Regex("\\s+"), " ").trim()

    private fun readAudioForTranscription(track: Track, maxBytes: Int): Pair<ByteArray, String>? {
        val trackUri = Uri.parse(track.uri)
        val audioBytes = runCatching {
            when (trackUri.scheme) {
                "file" -> trackUri.path?.let { File(it) }?.takeIf { it.isFile }?.readBytes()
                else -> context.contentResolver.openInputStream(trackUri)?.use { it.readBytes() }
            }
        }.getOrNull() ?: return null
        if (audioBytes.isEmpty() || audioBytes.size > maxBytes) {
            return null
        }
        return audioBytes to resolveAudioMimeType(trackUri)
    }

    private fun resolveAudioMimeType(uri: Uri): String {
        context.contentResolver.getType(uri)?.takeIf { it.isNotBlank() }?.let { return it }
        val ext = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
            ?.lowercase()
            ?.takeIf { it.isNotBlank() }
            ?: uri.path?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return when (ext) {
            "m4a", "mp4" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "webm" -> "audio/webm"
            "aac" -> "audio/aac"
            else -> "audio/mpeg"
        }
    }

    private fun extensionForMimeType(mimeType: String): String = when {
        mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) -> "m4a"
        mimeType.contains("ogg", ignoreCase = true) -> "ogg"
        mimeType.contains("flac", ignoreCase = true) -> "flac"
        mimeType.contains("wav", ignoreCase = true) -> "wav"
        mimeType.contains("webm", ignoreCase = true) -> "webm"
        else -> "mp3"
    }

    private fun postGroqTranscription(
        apiKey: String,
        audioBytes: ByteArray,
        fileName: String,
        mimeType: String,
    ): JSONObject? {
        val boundary = "----NotaGroqBoundary${System.currentTimeMillis()}"
        val connection = (URL(GROQ_TRANSCRIPTION_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = GEMINI_CONNECT_TIMEOUT_MS
            readTimeout = GEMINI_READ_TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        return try {
            connection.outputStream.use { out ->
                fun writeField(name: String, value: String) {
                    out.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
                    out.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray(Charsets.UTF_8))
                    out.write("$value\r\n".toByteArray(Charsets.UTF_8))
                }
                writeField("model", GROQ_WHISPER_MODEL)
                writeField("response_format", "verbose_json")
                writeField("timestamp_granularities[]", "word")
                writeField("timestamp_granularities[]", "segment")
                out.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
                out.write(
                    "Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n"
                        .toByteArray(Charsets.UTF_8),
                )
                out.write("Content-Type: $mimeType\r\n\r\n".toByteArray(Charsets.UTF_8))
                out.write(audioBytes)
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
            }
            if (connection.responseCode !in 200..299) return null
            val responseText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            JSONObject(responseText)
        } finally {
            connection.disconnect()
        }
    }

    private fun buildEnhancedLrcFromWhisperJson(json: JSONObject): String? {
        val segments = json.optJSONArray("segments")
        val words = json.optJSONArray("words")
        data class TimedWord(val text: String, val startSec: Double)

        val wordList = buildList {
            if (words != null) {
                for (i in 0 until words.length()) {
                    val obj = words.optJSONObject(i) ?: continue
                    val word = obj.optString("word").trim()
                    if (word.isBlank()) continue
                    add(TimedWord(word, obj.optDouble("start", 0.0)))
                }
            }
        }

        val lines = mutableListOf<String>()
        if (segments != null && segments.length() > 0) {
            var wordCursor = 0
            for (i in 0 until segments.length()) {
                val seg = segments.optJSONObject(i) ?: continue
                val segStart = seg.optDouble("start", 0.0)
                val segEnd = seg.optDouble("end", segStart)
                val segText = seg.optString("text").trim()
                if (segText.isBlank()) continue

                val segWords = mutableListOf<TimedWord>()
                while (wordCursor < wordList.size && wordList[wordCursor].startSec <= segEnd + 0.08) {
                    if (wordList[wordCursor].startSec >= segStart - 0.15) {
                        segWords.add(wordList[wordCursor])
                    }
                    wordCursor++
                }
                val linePrefix = formatLrcBracketTime(segStart)
                if (segWords.isNotEmpty()) {
                    val joinedWords = segWords.joinToString(" ") { w ->
                        "${formatLrcAngleTime(w.startSec)}${w.text}"
                    }
                    lines.add("$linePrefix $joinedWords")
                } else {
                    lines.add("$linePrefix $segText")
                }
            }
        } else if (wordList.isNotEmpty()) {
            wordList.chunked(8).forEach { chunk ->
                val linePrefix = formatLrcBracketTime(chunk.first().startSec)
                val joined = chunk.joinToString(" ") { w -> "${formatLrcAngleTime(w.startSec)}${w.text}" }
                lines.add("$linePrefix $joined")
            }
        } else {
            val plain = json.optString("text").trim()
            if (plain.isNotBlank()) return plain
        }
        return lines.joinToString("\n").takeIf { it.isNotBlank() }
    }

    private fun formatLrcBracketTime(seconds: Double): String {
        val totalCentis = (seconds.coerceAtLeast(0.0) * 100.0).toLong()
        val mins = totalCentis / 6000L
        val secs = (totalCentis % 6000L) / 100L
        val centis = totalCentis % 100L
        return "[${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}.${centis.toString().padStart(2, '0')}]"
    }

    private fun formatLrcAngleTime(seconds: Double): String {
        val totalCentis = (seconds.coerceAtLeast(0.0) * 100.0).toLong()
        val mins = totalCentis / 6000L
        val secs = (totalCentis % 6000L) / 100L
        val centis = totalCentis % 100L
        return "<${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}.${centis.toString().padStart(2, '0')}>"
    }

    private companion object {
        const val LYRICS_CACHE_DIR = "lyrics_cache"
        const val GEMINI_LYRICS_DIR = "gemini_lyrics"
        val PUBLIC_LYRICS_RELATIVE_PATH = "${Environment.DIRECTORY_DOCUMENTS}/Nota/Lyrics"
        const val GROQ_TRANSCRIPTION_URL = "https://api.groq.com/openai/v1/audio/transcriptions"
        const val GROQ_WHISPER_MODEL = "whisper-large-v3-turbo"
        const val MAX_GROQ_INLINE_BYTES = 24 * 1024 * 1024
        const val OFFSETS_PREFS_NAME = "nota_lyrics_offsets"
        const val CONNECT_TIMEOUT_MS = 5_000
        const val READ_TIMEOUT_MS = 7_000
        const val GEMINI_CONNECT_TIMEOUT_MS = 15_000
        const val GEMINI_READ_TIMEOUT_MS = 90_000
        const val MAX_GEMINI_INLINE_BYTES = 15 * 1024 * 1024
        const val GEMINI_ATTEMPTS_PER_MODEL = 2
        const val GEMINI_RETRY_DELAY_MS = 4_000L

        /** Tried in order. 3.1 Flash-Lite is the stable, fast default; the preview models often answer 503 under load. */
        val GEMINI_MODELS = listOf("gemini-3.1-flash-lite", "gemini-3-flash-preview", "gemini-3.5-flash")
        const val CACHE_TTL_MS = 6 * 60 * 60 * 1_000L
        const val MISS_CACHE_TTL_MS = 10 * 60 * 1_000L
        const val MIN_MATCH_SCORE = 75
        const val TRANSLATION_MIN_INTERVAL_MS = 600L
        const val TRANSLATION_CHUNK_MAX_CHARS = 900
        const val TRANSLATION_CHUNK_DELAY_MS = 200L
        const val TRANSLATION_SINGLE_LINE_DELAY_MS = 120L
        val LINGVA_INSTANCES = listOf("https://lingva.ml", "https://lingva.lunar.icu")
        const val USER_AGENT = "Nota/0.3.0 (https://github.com/XelilovTh/Nota)"

        val LRC_LINE_TS_REGEX = Regex("""\[\d{1,2}:\d{2}(?:\.\d{1,3})?\]""")
        val INLINE_LRC_SPLIT_REGEX = Regex("""([^\n])\s*(\[\d{1,2}:\d{2}(?:\.\d{1,3})?\])""")
        val SENTENCE_SPLIT_REGEX = Regex("""(?<=[.!?;,])\s+""")

        val GEMINI_SYSTEM_INSTRUCTION = """
            You are an audio lyric transcriber. Output ONLY synchronized lyrics in Enhanced LRC format.
            Rules:
            - Output one short sung phrase per line (roughly 4 to 10 words, breaking at natural musical or breath pauses).
            - Format each line as: [mm:ss.xx]<mm:ss.xx>word <mm:ss.xx>word ...
            - NEVER return a prose paragraph or join multiple phrases onto one line.
            - If word-level timing is uncertain, output standard line-by-line LRC instead: [mm:ss.xx]phrase
            - No commentary, no headers, no code fences, no translations.
            - If the audio has no sung vocals, output exactly: [INSTRUMENTAL]
            Example:
            [00:12.40]<00:12.40>Walking <00:12.85>down <00:13.10>the <00:13.35>quiet <00:13.80>street
            [00:15.20]<00:15.20>City <00:15.65>lights <00:16.05>beneath <00:16.50>my <00:16.90>feet
        """.trimIndent()

        fun normalizeLrcOutput(raw: String): String {
            val cleaned = raw
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace(Regex("""```[a-zA-Z]*\n?"""), "")
                .replace("```", "")
                .trim()
            if (cleaned.isEmpty() || cleaned.equals("INSTRUMENTAL", ignoreCase = true) || cleaned.equals("[INSTRUMENTAL]", ignoreCase = true)) {
                return cleaned
            }
            if (LRC_LINE_TS_REGEX.containsMatchIn(cleaned)) {
                val split = INLINE_LRC_SPLIT_REGEX.replace(cleaned, "$1\n$2")
                val rawLines = split.lineSequence()
                    .map { it.trim() }
                    .filter { LRC_LINE_TS_REGEX.containsMatchIn(it) && it.startsWith("[") }
                    .toList()
                if (rawLines.isNotEmpty()) {
                    return rawLines.joinToString("\n")
                }
            }
            val out = ArrayList<String>()
            for (para in cleaned.split('\n')) {
                val p = para.trim()
                if (p.isEmpty()) continue
                if (p.length <= 70) {
                    out.add(p)
                    continue
                }
                for (seg in p.split(SENTENCE_SPLIT_REGEX)) {
                    val s = seg.trim()
                    if (s.isEmpty()) continue
                    val words = s.split(Regex("""\s+"""))
                    if (words.size <= 10 && s.length <= 70) {
                        out.add(s)
                        continue
                    }
                    words.chunked(8).forEach { chunk -> out.add(chunk.joinToString(" ")) }
                }
            }
            return out.joinToString("\n")
        }
    }
}
