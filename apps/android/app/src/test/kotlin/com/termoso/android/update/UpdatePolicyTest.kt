package com.termoso.android.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val URL = "https://github.com/kuddl1337/termoso/releases/download/v0.12.1/termoso-0.12.1-arm64-v8a.apk"
private val SHA = "a".repeat(64)

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class UpdatePolicyTest {
    private fun release(
        tag: String = "v0.12.1",
        url: String = URL,
        digest: String = "sha256:$SHA",
        name: String = "termoso-0.12.1-arm64-v8a.apk",
    ) = """{"tag_name":"$tag","draft":false,"prerelease":false,"body":"notes",
        "assets":[{"name":"$name","browser_download_url":"$url","size":10,"digest":"$digest"}]}"""

    @Test
    fun tagsMapToGradleVersionCodes() {
        assertEquals(120100L, versionCodeOfTag("v0.12.1"))
        assertEquals(120102L, versionCodeOfTag("v0.12.1-fork.2"))
        for (bad in listOf("0.12.1", "v0.12", "v0.12.1-rc.1", "v0.12.1-fork.0", "v0.100.0")) {
            assertNull(bad, versionCodeOfTag(bad))
        }
    }

    @Test
    fun onlyHttpsAssetsOfTheFork() {
        assertTrue(isForkAssetUrl(URL))
        assertFalse(isForkAssetUrl(URL.replace("https", "http")))
        assertFalse(isForkAssetUrl(URL.replace("kuddl1337", "someone")))
        assertFalse(isForkAssetUrl(URL.replace("v0.12.1/", "../../../../other/repo/")))
        assertFalse(isForkAssetUrl(URL.replace("v0.12.1/", "%2e%2e/")))
        assertFalse(isForkAssetUrl(URL.replace("github.com", "github.com.example.org")))
        assertTrue(isAssetRedirectUrl("https://release-assets.githubusercontent.com/x?sig=1"))
        assertFalse(isAssetRedirectUrl("http://release-assets.githubusercontent.com/x"))
        assertFalse(isAssetRedirectUrl("https://raw.githubusercontent.com/x"))
    }

    @Test
    fun readsARelease() {
        val r = parseRelease(release())!!
        assertEquals("0.12.1", r.version)
        assertEquals(120100L, r.versionCode)
        assertEquals(SHA, r.sha256)
        assertNull(parseRelease(release(name = "latest.json")))
    }

    @Test
    fun rejectsUntrustworthyReleases() {
        for (json in listOf(
            release(tag = "nightly"),
            release(url = "https://example.org/a.apk"),
            release(digest = ""),
            release(digest = SHA),
            "not json",
        )) {
            assertThrows(UpdateException::class.java) { parseRelease(json) }
        }
    }

    @Test
    fun apkMustBeSameAppNewerAndSameKey() {
        val installed = ApkIdentity("app", 2, setOf("k"))
        checkApk(installed, ApkIdentity("app", 3, setOf("k")))
        for (bad in listOf(
            null,
            ApkIdentity("other", 3, setOf("k")),
            ApkIdentity("app", 2, setOf("k")),
            ApkIdentity("app", 3, setOf("x")),
            ApkIdentity("app", 3, setOf("k", "x")),
            ApkIdentity("app", 3, emptySet()),
        )) {
            assertThrows(UpdateException::class.java) { checkApk(installed, bad) }
        }
    }

    @Test
    fun startCheckRunsAtMostOnceADay() {
        val day = 24 * 60 * 60 * 1000L
        val now = 100 * day
        assertTrue(isStartCheckDue(0, now))
        assertFalse(isStartCheckDue(now, now))
        assertFalse(isStartCheckDue(now - day + 1, now))
        assertTrue(isStartCheckDue(now - day, now))
        // The clock was set back.
        assertTrue(isStartCheckDue(now + 1, now))
    }
}
