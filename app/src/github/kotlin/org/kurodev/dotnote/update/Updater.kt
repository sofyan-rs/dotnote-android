/**
 * Updates from the GitHub releases: finds a newer release, downloads the APK for this phone's
 * CPU and hands it to the system installer. Android only installs it over this app when both are
 * signed with the same key, so this works for the release-signed APKs published on GitHub.
 */
package org.kurodev.dotnote.update

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.UiText
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Release(
    val version: String,
    /** The notes from the release page, without the "Which APK?" table. */
    val notes: String,
    val prerelease: Boolean,
    val pageUrl: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
)

sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data object UpToDate : UpdateState

    data class Available(
        val release: Release,
    ) : UpdateState

    data class Downloading(
        val release: Release,
        val progress: Float,
    ) : UpdateState

    data class Failed(
        val message: UiText,
    ) : UpdateState
}

/** A failure with a message for the user (the dialog and the About row show it). */
private class UpdateException(
    val text: UiText,
) : Exception()

/** The message to show for [e]: ours, else the system's, else [fallback]. */
private fun messageOf(
    e: Exception,
    fallback: UiText,
): UiText = (e as? UpdateException)?.text ?: e.message?.let(UiText::raw) ?: fallback

object Updater {
    const val REPO = "https://github.com/sofyan-rs/dotnote-android"
    private const val RELEASES = "https://api.github.com/repos/sofyan-rs/dotnote-android/releases?per_page=20"
    private const val FEED = "$REPO/releases.atom"
    private val FEED_ENTRY = Regex("""<entry>.*?</entry>""", RegexOption.DOT_MATCHES_ALL)
    private val FEED_TAG = Regex("""/releases/tag/([^"]+)"""")
    private val FEED_CONTENT = Regex("""<content type="html">(.*?)</content>""", RegexOption.DOT_MATCHES_ALL)
    private val APK_NAME = Regex("""<code>([^<]+\.apk)</code>""")

    /** Release notes end with a table of the APKs from this heading on; the app hides it. */
    private const val DOWNLOADS_HEADING = "## Which APK?"
    private val DOWNLOADS_HTML = Regex("""<h2[^>]*>\s*Which APK\?\s*</h2>""")

    val state = MutableStateFlow<UpdateState>(UpdateState.Idle)

    /** The release the update dialog shows; null when it's closed. */
    val prompt = MutableStateFlow<Release?>(null)

    private var checkedOnStart = false

    /** Once per process, quietly: opens the update dialog only when there is an update. */
    suspend fun checkOnStart(context: Context) {
        if (checkedOnStart) return
        checkedOnStart = true
        check(context, prompt = true)
    }

    suspend fun check(
        context: Context,
        prompt: Boolean,
    ) {
        if (state.value is UpdateState.Checking || state.value is UpdateState.Downloading) return
        state.value = UpdateState.Checking
        state.value =
            try {
                val found = withContext(Dispatchers.IO) { latest(installedVersion(context)) }
                if (found == null) {
                    UpdateState.UpToDate
                } else {
                    if (prompt) this.prompt.value = found
                    UpdateState.Available(found)
                }
            } catch (e: Exception) {
                UpdateState.Failed(messageOf(e, UiText.res(R.string.update_check_failed)))
            }
    }

    fun installedVersion(context: Context): String = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"

    /**
     * The newest release above [current]. Pre-releases count only when [current] is one too, so
     * stable installs stay on stable releases.
     */
    private fun latest(current: String): Release? {
        val withPre = Version.parse(current)?.pre?.isNotEmpty() == true
        var best: Release? = null
        var bestVersion: Version? = null
        for (r in releases()) {
            if (r.prerelease && !withPre) continue
            val version = Version.parse(r.version) ?: continue
            if (bestVersion != null && version <= bestVersion) continue
            best = r
            bestVersion = version
        }
        val installed = Version.parse(current) ?: return best
        return best?.takeIf { bestVersion!! > installed }
    }

    /**
     * The releases with an APK, from the API. It allows 60 requests an hour per IP address without
     * a token (every phone behind one router shares them); past that, from the releases feed,
     * which has no such limit.
     */
    private fun releases(): List<Release> {
        val connection = open(RELEASES).apply { setRequestProperty("Accept", "application/vnd.github+json") }
        val limited =
            try {
                val code = connection.responseCode
                if (code in 200..299) return fromApi(connection.inputStream.bufferedReader().use { it.readText() })
                if (code != 403 && code != 429) throw UpdateException(UiText.res(R.string.update_github_answered, code))
                val reset = connection.getHeaderField("X-RateLimit-Reset")?.toLongOrNull()
                val minutes = reset?.let { (it - System.currentTimeMillis() / 1000 + 59) / 60 }?.coerceAtLeast(1)
                minutes?.let { UiText.plural(R.plurals.update_rate_limited_minutes, it.toInt()) }
                    ?: UiText.res(R.string.update_rate_limited)
            } finally {
                connection.disconnect()
            }
        return try {
            fromFeed()
        } catch (e: Exception) {
            throw UpdateException(limited)
        }
    }

    private fun fromApi(body: String): List<Release> {
        val releases = JSONArray(body)
        return (0 until releases.length()).map { releases.getJSONObject(it) }.filter { !it.optBoolean("draft") }.mapNotNull { r ->
            val assets = r.optJSONArray("assets") ?: return@mapNotNull null
            val apks = (0 until assets.length()).map { assets.getJSONObject(it) }.filter { it.optString("name").endsWith(".apk") }
            val name = pickApk(apks.map { it.optString("name") }) ?: return@mapNotNull null
            val apk = apks.first { it.optString("name") == name }
            Release(
                version = r.optString("tag_name").removePrefix("v"),
                notes = r.optString("body").substringBefore(DOWNLOADS_HEADING).trim(),
                prerelease = r.optBoolean("prerelease"),
                pageUrl = r.optString("html_url"),
                apkUrl = apk.optString("browser_download_url"),
                apkName = name,
                apkSize = apk.optLong("size"),
            )
        }
    }

    /**
     * The releases from the Atom feed: no drafts, no pre-release flag (a version with a suffix is
     * one), and the notes as HTML. The APKs are the ones named in the "Which APK?" table.
     */
    private fun fromFeed(): List<Release> {
        val xml =
            open(FEED).let { connection ->
                try {
                    if (connection.responseCode !in 200..299) {
                        throw UpdateException(UiText.res(R.string.update_github_answered, connection.responseCode))
                    }
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }
            }
        return FEED_ENTRY
            .findAll(xml)
            .mapNotNull { entry ->
                val tag = FEED_TAG.find(entry.value)?.groupValues?.get(1) ?: return@mapNotNull null
                val html =
                    FEED_CONTENT
                        .find(entry.value)
                        ?.groupValues
                        ?.get(1)
                        ?.let(::unescape) ?: ""
                val split = DOWNLOADS_HTML.find(html)?.range?.first ?: html.length
                val names = APK_NAME.findAll(html.substring(split)).map { unescape(it.groupValues[1]) }.toList()
                val apk = pickApk(names) ?: return@mapNotNull null
                val version = tag.removePrefix("v")
                Release(
                    version = version,
                    notes = htmlToText(html.substring(0, split)),
                    prerelease = version.substringBefore('+').contains('-'),
                    pageUrl = "$REPO/releases/tag/$tag",
                    apkUrl = "$REPO/releases/download/$tag/$apk",
                    apkName = apk,
                    apkSize = 0,
                )
            }.toList()
    }

    /**
     * The APK for this phone: the one built for its preferred CPU type (`Dotnote-1.2.0-arm64-v8a.apk`),
     * else the universal one, else any.
     */
    private fun pickApk(names: List<String>): String? {
        for (abi in Build.SUPPORTED_ABIS) names.firstOrNull { it.endsWith("-$abi.apk") }?.let { return it }
        return names.firstOrNull { it.endsWith("-universal.apk") } ?: names.firstOrNull()
    }

    /** Release notes HTML as the Markdown the API gives, near enough. */
    private fun htmlToText(html: String): String =
        unescape(
            html
                .replace(Regex("""<h(\d)[^>]*>""")) { "#".repeat(it.groupValues[1].toInt()) + " " }
                .replace(Regex("""<li[^>]*>"""), "- ")
                .replace(Regex("""</?strong>"""), "**")
                .replace(Regex("""</?code>"""), "`")
                .replace(Regex("""<[^>]+>"""), ""),
        ).replace(Regex("""\n{3,}"""), "\n\n").trim()

    private fun unescape(text: String) =
        text
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&amp;", "&")

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
        }

    /** Downloads [release]'s APK (unless it's already here) and opens the system installer. */
    suspend fun update(
        context: Context,
        release: Release,
    ) {
        val app = context.applicationContext
        // Without "Install unknown apps" for Dotnote the installer refuses; send the user there
        // first, then they tap Update again.
        if (!app.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${app.packageName}".toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        state.value = UpdateState.Downloading(release, 0f)
        try {
            val apk = withContext(Dispatchers.IO) { download(app, release) }
            state.value = UpdateState.Available(release)
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", apk)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            state.value = UpdateState.Failed(messageOf(e, UiText.res(R.string.update_download_failed)))
        }
    }

    private fun download(
        context: Context,
        release: Release,
    ): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(dir, release.apkName)
        if (apk.length() == release.apkSize && release.apkSize > 0) return apk
        // Older downloads are no use any more.
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, "${release.apkName}.part")
        val connection = open(release.apkUrl)
        try {
            if (connection.responseCode !in 200..299) {
                throw UpdateException(UiText.res(R.string.update_download_failed_code, connection.responseCode))
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) state.value = UpdateState.Downloading(release, done.toFloat() / total)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        if (!part.renameTo(apk)) throw UpdateException(UiText.res(R.string.update_save_failed))
        return apk
    }
}

/** A semantic version: 1.2.3, or 1.2.3-beta.1 (a pre-release, older than 1.2.3). */
data class Version(
    val core: List<Int>,
    val pre: List<String>,
) : Comparable<Version> {
    override fun compareTo(other: Version): Int {
        for (i in 0 until 3) {
            val c = core[i].compareTo(other.core[i])
            if (c != 0) return c
        }
        if (pre.isEmpty() || other.pre.isEmpty()) return other.pre.size.coerceAtMost(1) - pre.size.coerceAtMost(1)
        for (i in 0 until minOf(pre.size, other.pre.size)) {
            val a = pre[i]
            val b = other.pre[i]
            val an = a.toIntOrNull()
            val bn = b.toIntOrNull()
            val c =
                when {
                    an != null && bn != null -> an.compareTo(bn)
                    an != null -> -1
                    bn != null -> 1
                    else -> a.compareTo(b)
                }
            if (c != 0) return c
        }
        return pre.size.compareTo(other.pre.size)
    }

    companion object {
        fun parse(text: String): Version? {
            val main = text.trim().removePrefix("v").substringBefore('+')
            val core = main.substringBefore('-').split('.').map { it.toIntOrNull() ?: return null }
            if (core.size != 3) return null
            val pre = if ('-' in main) main.substringAfter('-').split('.') else emptyList()
            return Version(core, pre)
        }
    }
}
