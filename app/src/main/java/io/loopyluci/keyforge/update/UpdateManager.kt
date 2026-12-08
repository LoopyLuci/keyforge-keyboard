package io.loopyluci.keyforge.update

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

enum class UpdateMode { MANUAL, AUTO_DOWNLOAD, AUTO_INSTALL }

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val apkName: String,
    val notes: String,
)

object UpdatePrefs {
    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences("keyforge_updates", Context.MODE_PRIVATE)

    fun mode(context: Context): UpdateMode =
        runCatching { UpdateMode.valueOf(prefs(context).getString("mode", "MANUAL") ?: "MANUAL") }
            .getOrDefault(UpdateMode.MANUAL)

    fun setMode(context: Context, mode: UpdateMode) =
        prefs(context).edit().putString("mode", mode.name).apply()

    fun lastCheck(context: Context): Long = prefs(context).getLong("lastCheck", 0L)
    fun setLastCheck(context: Context, value: Long) = prefs(context).edit().putLong("lastCheck", value).apply()

    fun downloadedVersionCode(context: Context): Int = prefs(context).getInt("downloadedVersionCode", 0)
    fun setDownloadedVersionCode(context: Context, value: Int) = prefs(context).edit().putInt("downloadedVersionCode", value).apply()

    fun downloadedApkName(context: Context): String? = prefs(context).getString("downloadedApkName", null)
    fun setDownloadedApkName(context: Context, name: String?) = prefs(context).edit().putString("downloadedApkName", name).apply()
}

object UpdateManager {
    const val REPO_OWNER = "LoopyLuci"
    private var repoName = "keyforge-keyboard"

    fun init(context: Context, repo: String) {
        repoName = repo
    }

    private fun apiUrl(repo: String = repoName): String =
        "https://api.github.com/repos/$REPO_OWNER/$repo/releases/latest"

    suspend fun check(context: Context): UpdateInfo? = check(context, repoName)

    suspend fun check(context: Context, repo: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val currentName = currentVersionName(context)
        val info = fetchLatest(repo) ?: return@withContext null
        if (compareVersions(info.versionName, currentName) <= 0) return@withContext null
        info
    }

    /** Fetches the latest release's APK info WITHOUT comparing to any installed version.
     *  Used when checking a different app (e.g. Keyboard offering to install Voice). */
    suspend fun latestRelease(repo: String): UpdateInfo? = withContext(Dispatchers.IO) {
        fetchLatest(repo)
    }

    private suspend fun fetchLatest(repo: String): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val conn = java.net.URL(apiUrl(repo)).openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "KeyForge-Update")
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            if (conn.responseCode != 200) return@withContext null
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets") ?: return@withContext null
            val apk = (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                ?: return@withContext null
            val tag = json.optString("tag_name", "").removePrefix("v")
            val name = json.optString("name", "").ifBlank { tag }
            UpdateInfo(
                versionCode = parseVersionCode(name),
                versionName = name,
                apkUrl = apk.optString("browser_download_url"),
                apkName = apk.optString("name", "update.apk"),
                notes = json.optString("body", ""),
            )
        } catch (e: Exception) {
            null
        }
    }

    /** Compares two x.y[.z] version strings numerically. */
    fun compareVersions(a: String, b: String): Int {
        val pa = Regex("\\d+(?:\\.\\d+)*").find(a)?.value?.split('.')?.map { it.toInt() } ?: return 0
        val pb = Regex("\\d+(?:\\.\\d+)*").find(b)?.value?.split('.')?.map { it.toInt() } ?: return 0
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return if (x > y) 1 else -1
        }
        return 0
    }

    private fun parseVersionCode(version: String): Int {
        val nums = Regex("\\d+(?:\\.\\d+)*").find(version)?.value?.split('.')?.mapNotNull { it.toIntOrNull() } ?: return 0
        return nums.fold(1) { acc, p -> acc * 1000 + p }
    }

    fun currentVersionCode(context: Context): Int = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionCode
    } catch (e: Exception) { 0 }

    fun currentVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
    } catch (e: Exception) { "0" }

    fun apkFile(context: Context, info: UpdateInfo): File {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        return File(dir, info.apkName)
    }

    suspend fun download(context: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val target = apkFile(context, info)
            val conn = java.net.URL(info.apkUrl).openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 20000
            conn.readTimeout = 120000
            conn.connect()
            val total = conn.contentLengthLong
            val input = conn.inputStream
            val output = FileOutputStream(target)
            val buffer = ByteArray(64 * 1024)
            var done = 0L
            input.use { i -> output.use { o ->
                while (true) {
                    val read = i.read(buffer)
                    if (read == -1) break
                    o.write(buffer, 0, read)
                    done += read
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            } }
            target
        }
}