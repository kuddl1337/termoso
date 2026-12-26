package com.termoso.android.update

import org.json.JSONException
import org.json.JSONObject
import java.net.URI
import java.net.URISyntaxException

/** Release builds look for updates in this fork's releases; debug builds never do. */
const val UPDATES_ENABLED = true

/** Latest published release of the fork; drafts and pre-releases are never returned. */
const val LATEST_RELEASE_URL = "https://api.github.com/repos/kuddl1337/termoso/releases/latest"

private const val DOWNLOAD_PREFIX = "https://github.com/kuddl1337/termoso/releases/download/"

/** Where GitHub redirects release downloads to. */
private val ASSET_HOSTS = setOf("release-assets.githubusercontent.com", "objects.githubusercontent.com")

const val MAX_APK_BYTES = 300L * 1024 * 1024
private const val MAX_NOTES_CHARS = 4000

data class Release(
    val version: String,
    val versionCode: Long,
    val notes: String,
    val apkUrl: String,
    val size: Long,
    val sha256: String,
)

/** What has to hold for an APK before it is handed to the installer. */
data class ApkIdentity(val packageName: String, val versionCode: Long, val signers: Set<String>)

enum class UpdateError { Network, BadRelease, Checksum, WrongPackage, WrongSignature, Installer }

class UpdateException(val error: UpdateError, cause: Throwable? = null) : Exception(error.name, cause)

private val TAG = Regex("""v(\d{1,2})\.(\d{1,2})\.(\d{1,2})(?:-fork\.([1-9]\d?))?""")

/** `vX.Y.Z[-fork.N]` to the versionCode that app/build.gradle.kts gives that build. */
fun versionCodeOfTag(tag: String): Long? {
    val m = TAG.matchEntire(tag) ?: return null
    val (major, minor, patch, fork) = m.destructured
    val base = major.toLong() * 10_000 + minor.toLong() * 100 + patch.toLong()
    return base * 100 + (fork.toLongOrNull() ?: 0)
}

private fun httpsUri(url: String): URI? {
    val uri = try {
        URI(url)
    } catch (_: URISyntaxException) {
        return null
    }
    return uri.takeIf { it.scheme == "https" && it.rawUserInfo == null && it.port == -1 && it.host != null }
}

/** A release asset of this fork, as listed by the API. */
fun isForkAssetUrl(url: String): Boolean {
    val uri = httpsUri(url) ?: return false
    return url.startsWith(DOWNLOAD_PREFIX) && uri.normalize() == uri && '%' !in url
}

/** A redirect target while downloading such an asset. */
fun isAssetRedirectUrl(url: String): Boolean = httpsUri(url)?.host in ASSET_HOSTS

/**
 * Reads the API answer. Returns `null` when the release carries no arm64 APK (for example a
 * Windows-only release) and throws when it has one that cannot be trusted.
 */
fun parseRelease(json: String): Release? {
    try {
        val root = JSONObject(json)
        if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
        val assets = root.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull {
            val name = it.getString("name")
            name.startsWith("termoso-") && name.endsWith("-arm64-v8a.apk")
        } ?: return null
        val tag = root.getString("tag_name")
        val code = versionCodeOfTag(tag)
        val url = apk.getString("browser_download_url")
        val size = apk.getLong("size")
        val digest = apk.optString("digest")
        val sha256 = digest.removePrefix("sha256:").lowercase()
        if (code == null || !isForkAssetUrl(url) || size !in 1..MAX_APK_BYTES ||
            !digest.startsWith("sha256:") || !Regex("[0-9a-f]{64}").matches(sha256)
        ) {
            throw UpdateException(UpdateError.BadRelease)
        }
        val notes = if (root.isNull("body")) "" else root.optString("body").take(MAX_NOTES_CHARS)
        return Release(tag.removePrefix("v"), code, notes, url, size, sha256)
    } catch (e: JSONException) {
        throw UpdateException(UpdateError.BadRelease, e)
    }
}

/** Same app, strictly newer, same signing certificates. */
fun checkApk(installed: ApkIdentity, apk: ApkIdentity?) {
    if (apk == null || apk.packageName != installed.packageName || apk.versionCode <= installed.versionCode) {
        throw UpdateException(UpdateError.WrongPackage)
    }
    if (installed.signers.isEmpty() || apk.signers != installed.signers) {
        throw UpdateException(UpdateError.WrongSignature)
    }
}
