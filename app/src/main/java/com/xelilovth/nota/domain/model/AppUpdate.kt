package com.xelilovth.nota.domain.model

/** A newer release published on GitHub, reported by the daily usage ping. */
data class AppUpdate(
    val version: String,
    val downloadUrl: String,
)

object AppVersions {
    /** True when [candidate] (e.g. "0.4.3" or "v0.4.3") is newer than [current]. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parse(candidate) ?: return false
        val b = parse(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun parse(version: String): List<Int>? {
        val core = version.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        if (core.isEmpty()) return null
        return core.split('.').map { it.toIntOrNull() ?: return null }
    }
}
