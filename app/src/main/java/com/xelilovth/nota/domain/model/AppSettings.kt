package com.xelilovth.nota.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class OfflineStorageLocation {
    APP_INTERNAL,
    PUBLIC_MUSIC,
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hideShortTracks: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val offlineStorageLocation: OfflineStorageLocation = OfflineStorageLocation.APP_INTERNAL,
    val streamCacheSizeMb: Int = 500,
    /** Anonymous daily ping (random install ID + app version) that also checks for updates. */
    val usageStatsEnabled: Boolean = true,
    /** Live equalizer bars on the home-screen widget; off shows still bars and saves battery. */
    val widgetAnimationEnabled: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqPreset: String = "Flat",
    val eqBandsDb: List<Float> = DEFAULT_EQ_BANDS,
    val normalizeVolume: Boolean = false,
    /** Now Playing cover spins like a record (ported from Nota for Windows). */
    val vinylMode: Boolean = false,
) {
    companion object {
        val EQ_FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)
        val DEFAULT_EQ_BANDS = List(EQ_FREQUENCIES_HZ.size) { 0f }
        val EQ_PRESETS: Map<String, List<Float>> = linkedMapOf(
            "Flat" to List(10) { 0f },
            "Bass Boost" to listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f),
            "Vocal" to listOf(-2f, -1f, 0f, 2f, 4f, 4f, 3f, 1f, 0f, -1f),
            "Pop" to listOf(-1f, 1f, 3f, 4f, 2f, 0f, -1f, 1f, 2f, 2f),
            "Rock" to listOf(4f, 3f, 1f, -1f, -1f, 1f, 3f, 4f, 4f, 3f),
            "Electronic" to listOf(5f, 4f, 1f, 0f, -2f, 1f, 2f, 4f, 5f, 5f),
        )
    }
}
