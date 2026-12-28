package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class AppUpdateLogicTest {
    @Test fun websitePackagesStayOnTheirOwnChannel() {
        assertTrue(websiteUpdatesAllowed("web", true, false))
        assertFalse(websiteUpdatesAllowed("web", true, true))
        assertFalse(websiteUpdatesAllowed("web", false, false))
        assertFalse(websiteUpdatesAllowed("play", true, false))
        assertFalse(websiteUpdatesAllowed("galaxy", false, false))
    }
    @Test fun playControlsWhichBuildIsAvailable() {
        assertTrue(eligiblePlayUpdate(481, 494, true))
        assertFalse(eligiblePlayUpdate(481, 494, false))
        assertFalse(eligiblePlayUpdate(494, 494, true))
        assertFalse(eligiblePlayUpdate(494, 493, true))
    }

    private val sha = "a".repeat(64)
    private fun manifest(
        versionName: String = "1.4.0", versionCode: Int = 15,
        apkUrl: String = "https://holysteps.org/holysteps/apk/HolySteps-1.4.0-release.apk",
        sha256: String = sha, size: Long = 60_000_000L, notes: String = "Fixes",
    ) = """{"versionName":"$versionName","versionCode":$versionCode,"apkUrl":"$apkUrl","sha256":"$sha256","sizeBytes":$size,"releaseNotes":"$notes","releasedAt":"2026-11-11T12:00:00Z"}"""

    @Test fun validManifestParses() {
        val i = parseUpdateManifest(manifest())!!
        assertEquals("1.4.0", i.versionName); assertEquals(15, i.versionCode); assertEquals(60_000_000L, i.sizeBytes)
    }

    @Test fun hashIsNormalizedToLowercase() {
        assertEquals("a".repeat(64), parseUpdateManifest(manifest(sha256 = "A".repeat(64)))!!.sha256)
    }

    @Test fun otherHostsAreRejected() {
        for (u in listOf(
            "https://evil.example.com/holysteps/apk/HolySteps-1.4.0-release.apk",
            "https://holysteps.org.evil.com/holysteps/apk/HolySteps-1.4.0-release.apk",
            "https://holysteps.org@evil.com/holysteps/apk/HolySteps-1.4.0-release.apk",
            "https://evil.com@holysteps.org/holysteps/apk/HolySteps-1.4.0-release.apk",
        )) assertNull(u, parseUpdateManifest(manifest(apkUrl = u)))
    }

    @Test fun insecureOrOddUrlsAreRejected() {
        for (u in listOf(
            "http://holysteps.org/holysteps/apk/HolySteps-1.4.0-release.apk",
            "https://holysteps.org:8443/holysteps/apk/HolySteps-1.4.0-release.apk",
            "https://holysteps.org/holysteps/apk/HolySteps-1.4.0-release.apk?x=1",
            "https://holysteps.org/holysteps/apk/HolySteps-1.4.0-release.apk#f",
            "https://holysteps.org/other/HolySteps-1.4.0-release.apk",
            "https://holysteps.org/holysteps/apk/../x-release.apk",
            "https://holysteps.org/holysteps/apk/sub/HolySteps-release.apk",
            "https://holysteps.org/holysteps/apk/HolySteps-1.4.0.zip",
            "file:///sdcard/HolySteps-release.apk", "", "not a url",
        )) assertNull(u, parseUpdateManifest(manifest(apkUrl = u)))
    }

    @Test fun badFieldsAreRejected() {
        assertNull(parseUpdateManifest(manifest(sha256 = "abc")))
        assertNull(parseUpdateManifest(manifest(sha256 = "z".repeat(64))))
        assertNull(parseUpdateManifest(manifest(versionCode = 0)))
        assertNull(parseUpdateManifest(manifest(versionName = "1.4.0 <script>")))
        assertNull(parseUpdateManifest(manifest(size = 10)))
        assertNull(parseUpdateManifest(manifest(size = 900_000_000L)))
        assertNull(parseUpdateManifest("{not json"))
        assertNull(parseUpdateManifest("{}"))
        assertNull(parseUpdateManifest(""))
    }

    @Test fun releaseNotesAreTrimmedAndCapped() {
        val i = parseUpdateManifest(manifest(notes = "x".repeat(2000)))!!
        assertEquals(600, i.releaseNotes.length)
    }

    @Test fun availabilityIsStrictlyNewer() {
        val i = parseUpdateManifest(manifest(versionCode = 15))!!
        assertTrue(isUpdateAvailable(i, 14))
        assertFalse(isUpdateAvailable(i, 15))
        assertFalse(isUpdateAvailable(i, 16))   // never offers a downgrade
    }

    @Test fun sha256MatchesKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256Hex("abc".toByteArray()))
    }

    @Test fun lastCheckedText() {
        val now = 10_000_000_000L
        assertEquals("Not checked yet", lastCheckedText(0, now))
        assertEquals("Checked just now", lastCheckedText(now - 20_000, now))
        assertEquals("Checked 5 min ago", lastCheckedText(now - 5 * 60_000, now))
        assertEquals("Checked 3 h ago", lastCheckedText(now - 3 * 3_600_000, now))
        assertEquals("Checked 2 d ago", lastCheckedText(now - 2 * 86_400_000, now))
        assertEquals("Checked just now", lastCheckedText(now + 60_000, now))  // clock skew never goes negative
    }
}
