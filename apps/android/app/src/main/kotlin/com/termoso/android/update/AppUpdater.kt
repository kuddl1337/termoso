package com.termoso.android.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.CoroutineContext

private const val MAX_REDIRECTS = 3
private const val MAX_API_BYTES = 1024 * 1024
private const val TIMEOUT_MS = 30_000

/** Network, file and package-manager side of the updater. All calls block. */
class AppUpdater(private val context: Context) {
    private val apkFile get() = File(context.cacheDir, "updates/update.apk")

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        // Redirects are followed by hand so every hop is checked (the app allows cleartext).
        conn.instanceFollowRedirects = false
        conn.connectTimeout = TIMEOUT_MS
        conn.readTimeout = TIMEOUT_MS
        conn.setRequestProperty("User-Agent", "termoso-fork-updater")
        return conn
    }

    /** The newer release, or `null` when there is none. */
    fun check(): Release? {
        val json = try {
            val conn = open(LATEST_RELEASE_URL)
            try {
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                when (conn.responseCode) {
                    // No release published yet.
                    HttpURLConnection.HTTP_NOT_FOUND -> return null
                    HttpURLConnection.HTTP_OK -> {}
                    else -> throw UpdateException(UpdateError.Network)
                }
                conn.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        if (out.size() > MAX_API_BYTES) throw UpdateException(UpdateError.BadRelease)
                    }
                    out.toString("UTF-8")
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: IOException) {
            throw UpdateException(UpdateError.Network, e)
        }
        return parseRelease(json)?.takeIf { it.versionCode > installed().versionCode }
    }

    /** Downloads into the app's cache and verifies it. */
    fun download(release: Release, job: CoroutineContext, onProgress: (Int) -> Unit): File {
        val file = apkFile
        var ok = false
        try {
            file.parentFile?.mkdirs()
            file.delete()
            var url = release.apkUrl
            if (!isForkAssetUrl(url)) throw UpdateException(UpdateError.BadRelease)
            var redirects = 0
            var conn = open(url)
            while (conn.responseCode in 300..399) {
                val next = conn.getHeaderField("Location")
                conn.disconnect()
                if (++redirects > MAX_REDIRECTS || next == null || !isAssetRedirectUrl(next)) {
                    throw UpdateException(UpdateError.BadRelease)
                }
                url = next
                conn = open(url)
            }
            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) throw UpdateException(UpdateError.Network)
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                conn.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            job.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > release.size) throw UpdateException(UpdateError.Checksum)
                            out.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            onProgress((total * 100 / release.size).toInt())
                        }
                    }
                }
                if (total != release.size || digest.digest().hex() != release.sha256) {
                    throw UpdateException(UpdateError.Checksum)
                }
            } finally {
                conn.disconnect()
            }
            verify(file)
            ok = true
            return file
        } catch (e: IOException) {
            throw UpdateException(UpdateError.Network, e)
        } finally {
            if (!ok) file.delete()
        }
    }

    private fun verify(file: File) {
        val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, SIGNATURE_FLAGS)
        checkApk(installed(), info?.identity())
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Opens the Android install dialog; the user decides there. */
    fun install(file: File) {
        verify(file)
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: RuntimeException) {
            throw UpdateException(UpdateError.Installer, e)
        }
    }

    private fun installed(): ApkIdentity =
        context.packageManager.getPackageInfo(context.packageName, SIGNATURE_FLAGS).identity()
}

private val SIGNATURE_FLAGS =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        @Suppress("DEPRECATION")
        PackageManager.GET_SIGNATURES
    }

private fun PackageInfo.identity(): ApkIdentity {
    val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        signingInfo?.apkContentsSigners
    } else {
        @Suppress("DEPRECATION")
        signatures
    }
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        longVersionCode
    } else {
        @Suppress("DEPRECATION")
        versionCode.toLong()
    }
    val hashes = certs.orEmpty().map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).hex() }
    return ApkIdentity(packageName, code, hashes.toSet())
}

private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }
