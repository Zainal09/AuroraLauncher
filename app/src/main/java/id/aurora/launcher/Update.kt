package id.aurora.launcher

import android.content.Context
import id.aurora.launcher.logic.Updates
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

const val REPO = "Zainal09/AuroraLauncher"

sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data class Available(val tag: String, val url: String) : UpdateResult
    data class Failed(val reason: String) : UpdateResult
}

data class InstalledVersion(val name: String, val code: Int)

fun installedVersion(ctx: Context): InstalledVersion = try {
    val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
    InstalledVersion(pi.versionName ?: "?", pi.longVersionCode.toInt())
} catch (_: Exception) {
    InstalledVersion("?", 0)
}

/** Membaca rilis terbaru di GitHub (repo publik, tanpa login). */
suspend fun checkForUpdate(ctx: Context): UpdateResult = withContext(Dispatchers.IO) {
    try {
        val conn = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        if (conn.responseCode != 200) return@withContext UpdateResult.Failed("Server menjawab ${conn.responseCode}")
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val tag = json.optString("tag_name")
        if (!Updates.isNewer(tag, installedVersion(ctx).code)) return@withContext UpdateResult.UpToDate
        val assets = json.optJSONArray("assets")
        var url = json.optString("html_url")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) {
                    url = a.optString("browser_download_url")
                    break
                }
            }
        }
        UpdateResult.Available(tag, url)
    } catch (e: Exception) {
        UpdateResult.Failed("Tidak ada koneksi")
    }
}
