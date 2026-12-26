package com.music.bitchord.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.music.bitchord.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * BitChord ships as a sideloaded APK off GitHub Releases rather than through
 * a store, so there's nothing to push an update notice on its own — this
 * polls the releases (see [AppUpdateWork] for when) and compares them against the running
 * build. It asks every repo in [RELEASE_REPOS] and takes the newest version
 * any of them has, so a move of the repo doesn't strand installed apps. The phone app goes by the latest release's tag; the TV app,
 * which not every release ships, goes by the newest TV APK (see [findTvUpdate]).
 *
 * The update itself is also handled here: the release's `.apk` asset is
 * downloaded into the app's cache and handed to the system package installer,
 * so the whole round trip stays inside the app instead of bouncing out to a
 * browser.
 */
object AppUpdateChecker {

    data class UpdateInfo(
        val version: String,
        val releaseUrl: String,
        val apkUrl: String?,
        /** SHA-256 GitHub published for the asset, without the `sha256:` prefix. */
        val apkSha256: String? = null,
        val apkSize: Long? = null,
        /** The release's own Markdown body, shown as this update's "what's new". */
        val notes: String?,
    )

    internal data class UpdateAsset(
        val name: String,
        val url: String,
        val sha256: String?,
        val size: Long?,
    )

    private const val CACHE_SUBDIR = "updates"
    private const val PARTIAL_SUFFIX = ".part"
    private const val MAX_RETRIES = 5
    private const val RETRY_BASE_DELAY_MS = 1_000L

    /**
     * Owns the download so it isn't tied to the activity's composition: leaving
     * the app (or the window being recreated) no longer cancels it.
     */
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    /** The request currently in flight, so a cancel can interrupt it mid-read. */
    @Volatile
    private var activeCall: Call? = null

    /** Repozytorium, z którego aplikacja pobiera aktualizacje. */
    private val RELEASE_REPOS = listOf("Alixsmx/FHmusic")

    private fun releasesUrl(repo: String) = "https://api.github.com/repos/$repo/releases"
    private fun latestReleaseUrl(repo: String) = "${releasesUrl(repo)}/latest"
    /** Newest first; how far back the TV app looks for the last release that shipped it. */
    private fun recentReleasesUrl(repo: String) = "${releasesUrl(repo)}?per_page=30"
    private const val TV_APK_PREFIX = "FHMusicTV-"

    private val json = Json { ignoreUnknownKeys = true }

    /** Counts asks, from Settings, to bring the update's window back up. */
    private val _asks = MutableStateFlow(0)
    val asks = _asks.asStateFlow()
    fun askToShow() { _asks.value++ }

    private val _available = MutableStateFlow<UpdateInfo?>(null)
    val available = _available.asStateFlow()

    /** Where this update's APK download currently stands, for the dialog's progress row. */
    sealed interface DownloadState {
        data object Idle : DownloadState
        data class Downloading(val fraction: Float) : DownloadState
        data class Ready(val file: File) : DownloadState
        data class Failed(val message: String) : DownloadState
    }

    private val _download = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val download = _download.asStateFlow()

    /** Set from the UI thread when the user cancels; polled between network reads. */
    @Volatile
    private var downloadCancelled = false

    /** The release this app would update to, and the version it would get from it. */
    internal data class Candidate(
        val release: JsonObject,
        val version: String,
        val asset: UpdateAsset?,
    )

    /** How the last look for an update ended, for the row in Settings. */
    enum class CheckState { NONE, CHECKING, UP_TO_DATE, FAILED }

    private val _checkState = MutableStateFlow(CheckState.NONE)
    val checkState = _checkState.asStateFlow()

    /** When an answer was last had in this process; 0 before the first. */
    @Volatile
    var lastCheckAt = 0L
        private set

    /**
     * The minute's look: one tiny request to the releases page, which only names the newest tag in
     * its redirect. It has none of the API's limit of 60 an hour, and the API is asked just when
     * that tag is a version neither installed nor already on offer.
     */
    suspend fun checkQuietly() = withContext(Dispatchers.IO) {
        if (_checkState.value == CheckState.CHECKING || _download.value is DownloadState.Downloading) return@withContext
        val tag = runCatching {
            val request = Request.Builder().url("https://github.com/${RELEASE_REPOS.first()}/releases/latest").head().build()
            probe.newCall(request).execute().use { tagIn(it.header("Location")) }
        }.getOrNull() ?: return@withContext
        lastCheckAt = System.currentTimeMillis()
        if (isNewer(tag, _available.value?.version ?: BuildConfig.VERSION_NAME)) check()
        else if (_checkState.value != CheckState.CHECKING) _checkState.value = CheckState.UP_TO_DATE
    }

    /** The version at the end of ".../releases/tag/v1.2.3"; null for anything else. */
    internal fun tagIn(location: String?): String? =
        location?.substringAfter("/releases/tag/", "")?.removePrefix("v")?.takeIf { VERSION.matches(it) }

    private val probe by lazy {
        Http.client.newBuilder().followRedirects(false).callTimeout(15, java.util.concurrent.TimeUnit.SECONDS).build()
    }

    suspend fun check() = withContext(Dispatchers.IO) {
        _checkState.value = CheckState.CHECKING
        val answered = runCatching {
            val prefix = BuildConfig.UPDATE_APK_PREFIX
            val abis = Build.SUPPORTED_ABIS.toList()
            val isTv = prefix == TV_APK_PREFIX
            val candidate = newest(RELEASE_REPOS.map { repo -> candidateFrom(repo, isTv, abis, prefix) })
                ?: return@runCatching false
            val release = candidate.release
            val url = release["html_url"]?.jsonPrimitive?.contentOrNull ?: return@runCatching false
            val asset = candidate.asset
            if (isNewer(candidate.version, BuildConfig.VERSION_NAME)) {
                _available.value = UpdateInfo(
                    version = candidate.version,
                    releaseUrl = url,
                    apkUrl = asset?.url,
                    apkSha256 = asset?.sha256,
                    apkSize = asset?.size,
                    notes = release["body"]?.jsonPrimitive?.contentOrNull,
                )
            }
            true
        }.getOrDefault(false)
        if (answered) lastCheckAt = System.currentTimeMillis()
        _checkState.value = if (answered) CheckState.UP_TO_DATE else CheckState.FAILED
    }

    /**
     * The version a release is of: its tag, or, when that names no version
     * ("Music"), the one in the name of its APK.
     */
    internal fun versionOf(tag: String, assets: List<String>, prefix: String): String? =
        tag.removePrefix("v").takeIf { VERSION.matches(it) }
            ?: assets.firstNotNullOfOrNull { name ->
                name.takeIf { it.startsWith(prefix, ignoreCase = true) }
                    ?.drop(prefix.length)?.removePrefix("v")
                    ?.substringBeforeLast(".apk")?.substringBefore('_')
                    ?.takeIf { VERSION.matches(it) }
            }

    private val VERSION = Regex("""\d+(\.\d+)*(-[A-Za-z0-9]+)?""")

    /**
     * What one repo offers this app: its latest release, or for the TV app its
     * newest TV APK. Null when the repo doesn't exist (yet), can't be reached,
     * or has nothing for this app, so one repo's failure never hides the other.
     */
    private fun candidateFrom(repo: String, isTv: Boolean, abis: List<String>, prefix: String): Candidate? =
        runCatching {
            val request = Request.Builder()
                .url(if (isTv) recentReleasesUrl(repo) else latestReleaseUrl(repo))
                .build()
            val body = Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            } ?: return@runCatching null
            val parsed = json.parseToJsonElement(body)
            if (isTv) {
                findTvUpdate(parsed as? JsonArray ?: return@runCatching null, abis, prefix)
            } else {
                val release = parsed as? JsonObject ?: return@runCatching null
                val tag = release["tag_name"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null
                val names = (release["assets"] as? JsonArray).orEmpty()
                    .mapNotNull { (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull }
                val version = versionOf(tag, names, prefix) ?: return@runCatching null
                Candidate(release, version, selectUpdateApk(release, abis, prefix))
            }
        }.getOrNull()

    /**
     * The highest version among the repos' candidates. On a tie the earlier
     * repo's wins, which is the new one: the same release seen through the old
     * repo's redirect is no different, and the new repo's links stay current.
     */
    internal fun newest(candidates: List<Candidate?>): Candidate? {
        var best: Candidate? = null
        for (candidate in candidates) {
            if (candidate == null) continue
            if (best == null || isNewer(candidate.version, best.version)) best = candidate
        }
        return best
    }

    /**
     * A release only carries the TV app when the TV app changed, so the latest
     * release says nothing about it. This takes the highest-versioned TV APK
     * among the recent releases instead, reading the version off the file's
     * name (`BitChordTV-v1.11.apk`) rather than the release's tag, so an older
     * TV build attached to a newer release is not offered as that newer one.
     * Null when none of them has a TV APK for this device.
     */
    internal fun findTvUpdate(
        releases: JsonArray,
        supportedAbis: List<String>,
        prefix: String,
    ): Candidate? {
        var best: Candidate? = null
        for (release in releases.filterIsInstance<JsonObject>()) {
            // What `releases/latest` leaves out on its own.
            if (release["draft"]?.jsonPrimitive?.contentOrNull == "true") continue
            if (release["prerelease"]?.jsonPrimitive?.contentOrNull == "true") continue
            val asset = selectUpdateApk(release, supportedAbis, prefix) ?: continue
            val version = asset.name.substring(prefix.length)
                .dropLast(".apk".length)
                .substringBefore('_')
                .removePrefix("v")
            if (version.firstOrNull()?.isDigit() != true) continue
            if (best == null || isNewer(version, best.version)) {
                best = Candidate(release, version, asset)
            }
        }
        return best
    }

    /**
     * Wipes any APK left over from a previous run. Called once at cold start
     * so a downloaded update is only ever "Install Now" for the session that
     * downloaded it — the next launch starts clean rather than trying to work
     * out whether a leftover file is still good.
     */
    suspend fun clearCache(context: Context) = withContext(Dispatchers.IO) {
        // The download now outlives the activity, so this can run in a process
        // that is still downloading, or already holds a finished APK that the
        // dialog offers as "Install Now": leave both alone.
        if (downloadJob?.isActive == true || _download.value is DownloadState.Ready) return@withContext
        // A half-finished `.part` file is kept on purpose: it is what lets an
        // interrupted download pick up where it stopped instead of starting over
        // (a leftover for an older version is removed by the next [downloadApk]).
        File(context.cacheDir, CACHE_SUBDIR).listFiles()?.forEach {
            if (!it.name.endsWith(PARTIAL_SUFFIX)) it.delete()
        }
    }

    /**
     * One release carries the phone app and the TV app, each as a universal
     * APK plus per-ABI splits:
     *
     *     BitChord-v1.8.apk     BitChord-v1.8_arm64-v8a.apk     ...
     *     BitChordTV-v1.8.apk   BitChordTV-v1.8_arm64-v8a.apk   ...
     *
     * so this app's APKs are the ones named with its own
     * [BuildConfig.UPDATE_APK_PREFIX] — "BitChord-" never matches a TV file,
     * since the prefix ends at the hyphen. The universal build (no `_ABI`
     * suffix) is taken first, as it installs anywhere; failing that, the split
     * for this device's ABI. A release with neither leaves
     * [UpdateInfo.apkUrl] null and the UI falls back to opening the releases
     * page.
     */
    /**
     * Pick this device's APK: its own ABI split first, then the universal file.
     * Every asset's published digest and size travel with it so the download
     * can be verified before the installer sees it.
     */
    internal fun selectUpdateApk(
        release: JsonObject,
        supportedAbis: List<String>,
        prefix: String,
    ): UpdateAsset? {
        val apks = release["assets"]?.jsonArray
            ?.mapNotNull { it as? JsonObject }
            ?.mapNotNull { asset ->
                val name = asset["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val url = asset["browser_download_url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val ours = name.startsWith(prefix, ignoreCase = true) &&
                    name.endsWith(".apk", ignoreCase = true) &&
                    asset["state"]?.jsonPrimitive?.contentOrNull == "uploaded"
                if (!ours) return@mapNotNull null
                val digest = asset["digest"]?.jsonPrimitive?.contentOrNull
                    ?.removePrefix("sha256:")
                    ?.takeIf { it.length == 64 }
                val size = asset["size"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                UpdateAsset(name, url, digest, size)
            }
            .orEmpty()

        supportedAbis.forEach { abi ->
            apks.firstOrNull { it.name.substringBeforeLast('.').endsWith("_$abi", ignoreCase = true) }
                ?.let { return it }
        }
        return apks.firstOrNull { asset ->
            asset.name.substringBeforeLast('.').substringAfter(prefix).none { it == '_' }
        }
    }

    /**
     * Starts the download on the checker's own scope, so it keeps going when
     * the activity is closed or recreated. Does nothing if one is already
     * running.
     */
    fun startDownload(context: Context) {
        if (downloadJob?.isActive == true) return
        val appContext = context.applicationContext
        // A cancelled download is no longer "active" but may still be winding
        // down; let it finish first, or it would see downloadCancelled reset by
        // this one and keep writing into the same `.part` file.
        val previous = downloadJob
        downloadJob = downloadScope.launch {
            previous?.join()
            downloadApk(appContext)
        }
    }

    /**
     * Streams the current update's APK into the app cache, reporting progress
     * through [download]. The bytes land in a `.part` file that is kept if the
     * transfer breaks (dropped connection, app killed): the next attempt asks
     * the server for the rest with an HTTP Range request. Network errors and
     * transient server answers are retried a few times with a growing delay.
     * A finished file survives a cancelled dialog: until the state is reset,
     * "Install Now" comes straight back without a second download.
     */
    suspend fun downloadApk(context: Context): Unit = withContext(Dispatchers.IO) {
        val info = _available.value ?: return@withContext
        val url = info.apkUrl ?: return@withContext
        downloadCancelled = false
        _download.value = DownloadState.Downloading(0f)

        val dir = File(context.cacheDir, CACHE_SUBDIR).apply { mkdirs() }
        val target = File(dir, "fhmusic-${info.version}.apk")
        val partial = File(dir, target.name + PARTIAL_SUFFIX)
        // Drop anything that isn't this version's partial download.
        dir.listFiles()?.forEach { if (it != partial) it.delete() }

        var attempt = 0
        while (true) {
            try {
                if (!transfer(url, partial)) {
                    _download.value = DownloadState.Idle
                    return@withContext
                }
                // Checked on the finished file rather than while streaming, so a
                // download that was resumed across several attempts is covered too.
                val failure = verifyDownload(info.apkSize, info.apkSha256, partial)
                if (failure != null) {
                    // Never leave a file that failed verification where a later
                    // install could pick it up.
                    partial.delete()
                    _download.value = DownloadState.Failed(failure)
                    return@withContext
                }
                // Not worth failing the whole download over: if the move
                // doesn't take, the next pass finds the partial already
                // complete (416) and tries the move again.
                if (!partial.renameTo(target)) throw IOException("Nie udało się zapisać aktualizacji")
                _download.value = DownloadState.Ready(target)
                return@withContext
            } catch (e: CancellationException) {
                _download.value = DownloadState.Idle
                throw e
            } catch (e: IOException) {
                if (downloadCancelled) {
                    _download.value = DownloadState.Idle
                    return@withContext
                }
                if (++attempt > MAX_RETRIES) {
                    _download.value = DownloadState.Failed(e.message ?: "Pobieranie nie powiodło się")
                    return@withContext
                }
                // delay() throws CancellationException if the job is cancelled
                // while waiting, which is deliberately left to propagate.
                delay(RETRY_BASE_DELAY_MS shl (attempt - 1))
            } catch (e: Exception) {
                _download.value = if (downloadCancelled) {
                    DownloadState.Idle
                } else {
                    DownloadState.Failed(e.message ?: "Pobieranie nie powiodło się")
                }
                return@withContext
            }
        }
    }

    /** Answers that usually go away on their own, so are worth another attempt. */
    private fun isTransient(code: Int) =
        code == 408 || code == 425 || code == 429 || code >= 500

    /**
     * One pass at fetching [url] into [partial], continuing from whatever is
     * already there. Returns false if the user cancelled (the partial file is
     * left for a later resume), true once the file is complete, and throws
     * [IOException] for anything worth another attempt.
     */
    internal fun transfer(url: String, partial: File): Boolean {
        val have = partial.length()
        val request = Request.Builder().url(url)
            // Plain bytes only: a compressed range could not be appended to
            // the file on disk.
            .header("Accept-Encoding", "identity")
            .apply { if (have > 0) header("Range", "bytes=$have-") }
            .build()
        val call = Http.client.newCall(request)
        activeCall = call
        try {
            if (downloadCancelled) return false
            call.execute().use { response ->
                if (response.code == 416) {
                    // The server has nothing past what we hold: either the partial
                    // is already the whole file, or it doesn't belong to this file.
                    val size = response.header("Content-Range")?.substringAfter("/")?.toLongOrNull()
                    if (size == have) return true
                    partial.delete()
                    throw IOException("Pobieranie zaczęto od nowa")
                }
                if (isTransient(response.code)) throw IOException("Pobieranie nie powiodło się: HTTP ${response.code}")
                check(response.isSuccessful) { "Pobieranie nie powiodło się: HTTP ${response.code}" }
                val body = response.body ?: throw IOException("Serwer zwrócił pusty plik")

                // 206 continues the partial file, but only if it starts where
                // we left off; a plain 200 means the server ignored the Range
                // header and is sending everything again.
                val resumed = response.code == 206 && have > 0
                if (resumed) {
                    val start = response.header("Content-Range")
                        ?.removePrefix("bytes ")?.substringBefore("-")?.toLongOrNull()
                    if (start != have) {
                        partial.delete()
                        throw IOException("Serwer wznowił pobieranie w złym miejscu")
                    }
                }
                val offset = if (resumed) have else 0L
                val remaining = body.contentLength().takeIf { it > 0 }
                val total = remaining?.let { it + offset }

                var written = offset
                body.byteStream().use { input ->
                    java.io.FileOutputStream(partial, resumed).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (downloadCancelled) return false
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            written += read
                            total?.let {
                                _download.value =
                                    DownloadState.Downloading((written.toFloat() / it).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                if (total != null && written != total) throw IOException("Połączenie zostało przerwane")
            }
        } finally {
            activeCall = null
        }
        return true
    }

    /**
     * Stops an in-flight download. The request is cancelled too, so a stalled
     * connection stops now instead of when its read times out; the partial
     * file stays for a later resume.
     */
    fun cancelDownload() {
        downloadCancelled = true
        activeCall?.cancel()
        downloadJob?.cancel()
    }

    /**
     * Checks a finished download against the size and SHA-256 GitHub published
     * for the asset. Returns what is wrong with it, or null if it is fine (or
     * the release published nothing to check against).
     */
    internal fun verifyDownload(expectedSize: Long?, expectedSha256: String?, file: File): String? {
        if (expectedSize != null && file.length() != expectedSize) {
            return "Rozmiar pobranego pliku nie zgadza się z wydaniem"
        }
        if (expectedSha256 != null) {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
            if (!expectedSha256.equals(actual, ignoreCase = true)) return "Pobrany plik nie przeszedł kontroli SHA-256"
        }
        return null
    }

    /** Back to square one after a failure, so the dialog offers Download again. */
    fun resetDownload() {
        _download.value = DownloadState.Idle
    }

    /**
     * Hands a downloaded APK to the system installer.
     *
     * Sideloaded apps need the user's blessing per app ("install unknown apps");
     * without it the installer intent silently does nothing on most ROMs, so
     * the user is sent to that one switch first and taps Install again after.
     * Some TV builds have no such settings screen; there the installer is
     * launched anyway and shows its own "not allowed" prompt with a way in.
     */
    fun installApk(context: Context, file: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val opened = runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                        .setData(Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess
            if (opened) return
        }
        // Digest and size are checked before this point; also refuse an APK
        // that is a different package, which would otherwise hand the user a
        // silent failed install after a 100 MB download.
        //
        // Reported through the download state, never thrown: both the phone
        // and TV dialogs call this straight from a click handler, so an
        // exception here would crash the app (e.g. a dev build offered the
        // release package).
        val archive = runCatching { context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) }.getOrNull()
        if (!isExpectedPackage(archive?.packageName, context.packageName)) {
            file.delete()
            _download.value = DownloadState.Failed("Pobrany plik to nie FH Music")
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_INSTALL_PACKAGE)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                .putExtra(Intent.EXTRA_RETURN_RESULT, true)
                .addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_ACTIVITY_NEW_TASK,
                ),
        )
    }

    /** Whether a downloaded APK's package is the one installed; an unreadable archive is not. */
    internal fun isExpectedPackage(archivePackage: String?, ownPackage: String): Boolean =
        archivePackage != null && archivePackage == ownPackage

    /** A version split into its numeric dotted parts and whether it carries a "-suffix" (e.g. "-beta2"). */
    private data class ParsedVersion(val parts: List<Int>, val isPreRelease: Boolean)

    private fun parseVersion(raw: String): ParsedVersion {
        val dash = raw.indexOf('-')
        val base = if (dash >= 0) raw.substring(0, dash) else raw
        return ParsedVersion(base.split(".").map { it.toIntOrNull() ?: 0 }, dash >= 0)
    }

    /**
     * Numeric, dot-separated comparison — "1.10" outranks "1.9" — with one
     * extra rule: a "-betaN" build (see the debug build type's
     * `versionNameSuffix` in app/build.gradle.kts) is treated as older than a
     * plain release of the same numbers, since the beta by definition predates
     * the tag it was testing toward. Without this, a beta and the release it
     * matches compare equal and testers never get nudged onto the real build.
     */
    private fun isNewer(latest: String, current: String): Boolean {
        val l = parseVersion(latest)
        val c = parseVersion(current)
        for (i in 0 until maxOf(l.parts.size, c.parts.size)) {
            val a = l.parts.getOrElse(i) { 0 }
            val b = c.parts.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return c.isPreRelease && !l.isPreRelease
    }
}
