package com.nexoworko.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.nexoworko.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class Release(val version: String, val notes: String, val url: String, val size: Long, val sha256: String?)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val percent: Int) : UpdateState
    data class Ready(val release: Release, val file: File) : UpdateState
    data class Failed(val message: String, val release: Release? = null) : UpdateState
}

/** Finds new versions on GitHub Releases, downloads the APK and hands it to Android's installer. */
class Updater(private val context: Context) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val busy = Mutex()
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state

    /** Quiet check every time the app starts, and twice a day while it stays open. Failures stay silent; the app must work in a basement gym. */
    suspend fun autoCheck(starting: Boolean) {
        // Debug builds have another app id and cannot be replaced by a release.
        if (BuildConfig.DEBUG) return
        if (!starting && System.currentTimeMillis() - prefs.getLong("checkedAt", 0) in 0 until AUTO_INTERVAL_MS) return
        check(quiet = true)
    }

    suspend fun check(quiet: Boolean = false) {
        if (!busy.tryLock()) return
        try {
            if (!quiet) _state.value = UpdateState.Checking
            val release = withContext(Dispatchers.IO) { latest() }
            prefs.edit().putLong("checkedAt", System.currentTimeMillis()).apply()
            _state.value = when {
                release != null && isNewer(release.version, BuildConfig.VERSION_NAME) -> UpdateState.Available(release)
                quiet -> UpdateState.Idle
                else -> UpdateState.UpToDate
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = if (quiet) UpdateState.Idle else UpdateState.Failed(e.friendly())
        } finally {
            busy.unlock()
        }
    }

    suspend fun download(release: Release) {
        if (!busy.tryLock()) return
        try {
            _state.value = UpdateState.Downloading(release, 0)
            val file = withContext(Dispatchers.IO) { fetch(release) }
            _state.value = UpdateState.Ready(release, file)
        } catch (e: CancellationException) {
            _state.value = UpdateState.Available(release)
            throw e
        } catch (e: Exception) {
            _state.value = UpdateState.Failed(e.friendly(), release)
        } finally {
            busy.unlock()
        }
    }

    fun canInstall() = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission() = context.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    fun install(ready: UpdateState.Ready) {
        if (!ready.file.exists()) {
            // Android may clear the cache at any time.
            _state.value = UpdateState.Available(ready.release)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", ready.file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun latest(): Release? {
        val request = Request.Builder().url(LATEST).header("Accept", "application/vnd.github+json").header("User-Agent", "nexoworko").build()
        http.newCall(request).execute().use { r ->
            if (r.code == 404) return null
            if (r.code == 403 || r.code == 429) throw UpdateError("GitHub is busy. Try again in an hour")
            if (!r.isSuccessful) throw UpdateError("GitHub answered with error ${r.code}")
            return parse(r.body!!.string())
        }
    }

    private suspend fun fetch(release: Release): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, "nexoworko-${release.version}.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        http.newCall(Request.Builder().url(release.url).header("User-Agent", "nexoworko").build()).execute().use { r ->
            if (!r.isSuccessful) throw UpdateError("Download failed with error ${r.code}")
            val total = r.body!!.contentLength().takeIf { it > 0 } ?: release.size
            var done = 0L
            var shown = 0
            r.body!!.byteStream().use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        kotlin.coroutines.coroutineContext.ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        done += n
                        val percent = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                        if (percent != shown) { shown = percent; _state.value = UpdateState.Downloading(release, percent) }
                    }
                }
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        val packageName = context.packageManager.getPackageArchiveInfo(file.path, 0)?.packageName
        // Android itself also refuses an APK that is signed with another key.
        if ((release.sha256 != null && release.sha256 != hash) || packageName != context.packageName) {
            file.delete()
            throw UpdateError("The download was damaged. Try again")
        }
        return file
    }

    private class UpdateError(message: String) : Exception(message)

    private fun Exception.friendly() = when (this) {
        is UpdateError -> message!!
        is IOException -> "No connection. Try again later"
        else -> "Something went wrong with the update"
    }

    @Serializable
    private data class GitHubRelease(
        @SerialName("tag_name") val tag: String,
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<Asset> = emptyList(),
    )

    @Serializable
    private data class Asset(
        val name: String,
        val size: Long = 0,
        val digest: String? = null,
        @SerialName("browser_download_url") val url: String,
    )

    companion object {
        private const val REPO = "donkeyhigh/nexoworko"
        private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
        private const val AUTO_INTERVAL_MS = 12 * 60 * 60 * 1000L
        private val json = Json { ignoreUnknownKeys = true }

        /** Null when the release has no APK that can be installed. */
        internal fun parse(text: String): Release? {
            val r = json.decodeFromString<GitHubRelease>(text)
            if (r.draft || r.prerelease) return null
            val apk = r.assets.firstOrNull { it.name.endsWith(".apk") && it.url.startsWith("https://github.com/$REPO/releases/download/") } ?: return null
            return Release(
                version = r.tag.removePrefix("v"), notes = r.body.orEmpty().trim(), url = apk.url, size = apk.size,
                sha256 = apk.digest?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase(),
            )
        }

        internal fun isNewer(remote: String, local: String): Boolean {
            fun parts(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val a = parts(remote)
            val b = parts(local)
            for (i in 0 until maxOf(a.size, b.size)) {
                val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
                if (d != 0) return d > 0
            }
            return false
        }
    }
}
