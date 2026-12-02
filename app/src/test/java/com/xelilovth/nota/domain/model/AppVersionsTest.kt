package com.xelilovth.nota.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionsTest {
    @Test
    fun newerPatchMinorMajorAreDetected() {
        assertTrue(AppVersions.isNewer("0.4.2", "0.4.1"))
        assertTrue(AppVersions.isNewer("0.5.0", "0.4.9"))
        assertTrue(AppVersions.isNewer("1.0", "0.9.9"))
        assertTrue(AppVersions.isNewer("0.4.10", "0.4.9"))
    }

    @Test
    fun sameOrOlderIsNotNewer() {
        assertFalse(AppVersions.isNewer("0.4.1", "0.4.1"))
        assertFalse(AppVersions.isNewer("0.4", "0.4.0"))
        assertFalse(AppVersions.isNewer("0.4.0", "0.4.1"))
    }

    @Test
    fun prefixesAndSuffixesAreTolerated() {
        assertTrue(AppVersions.isNewer("v0.4.2", "0.4.1"))
        assertTrue(AppVersions.isNewer("0.4.2", "0.4.1-debug"))
    }

    @Test
    fun garbageIsNeverNewer() {
        assertFalse(AppVersions.isNewer("", "0.4.1"))
        assertFalse(AppVersions.isNewer("latest", "0.4.1"))
        assertFalse(AppVersions.isNewer("0.4.2", "dev"))
    }
}
