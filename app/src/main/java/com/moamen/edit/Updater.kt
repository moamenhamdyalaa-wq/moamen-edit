package com.moamen.edit

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** In-app update: reads the GitHub release feed for this app's own repo. */
object Updater {

    const val REPO = "moamenhamdyalaa-wq/moamen-edit"

    data class Info(val version: String, val notes: String, val url: String, val size: Long)

    suspend fun check(current: String): Info? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
            conn.connectTimeout = 12000
            conn.readTimeout = 12000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "MoamenEdit")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val o = JSONObject(body)
            val tag = o.optString("tag_name").trim()
            if (tag.isEmpty()) return@runCatching null
            val assets = o.optJSONArray("assets")
            var url = ""
            var size = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    if (a.optString("name").endsWith(".apk", true)) {
                        url = a.optString("browser_download_url")
                        size = a.optLong("size", 0L)
                        break
                    }
                }
            }
            if (url.isEmpty()) return@runCatching null
            Info(tag.removePrefix("v").removePrefix("V"), o.optString("body", ""), url, size)
        }.getOrNull()
    }

    fun isNewer(current: String, remote: String): Boolean {
        fun parts(s: String): List<Int> =
            s.split(".").map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(current)
        val b = parts(remote)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = if (i < a.size) a[i] else 0
            val y = if (i < b.size) b[i] else 0
            if (y > x) return true
            if (y < x) return false
        }
        return false
    }

    suspend fun download(ctx: Context, info: Info, onProgress: (Int) -> Unit): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(ctx.cacheDir, "moamen-edit-update.apk")
                if (file.exists()) file.delete()
                var current = URL(info.url)
                var conn: HttpURLConnection
                var hops = 0
                while (true) {
                    conn = current.openConnection() as HttpURLConnection
                    conn.connectTimeout = 15000
                    conn.readTimeout = 30000
                    conn.instanceFollowRedirects = false
                    conn.setRequestProperty("User-Agent", "MoamenEdit")
                    val code = conn.responseCode
                    if (code in 300..399 && hops < 5) {
                        val loc = conn.getHeaderField("Location") ?: break
                        current = URL(loc)
                        hops++
                        conn.disconnect()
                        continue
                    }
                    break
                }
                conn.connect()
                val total = conn.contentLength.toLong().let { if (it > 0) it else info.size }
                conn.inputStream.use { input ->
                    FileOutputStream(file).use { out ->
                        val buf = ByteArray(64 * 1024)
                        var read: Int
                        var done = 0L
                        while (true) {
                            read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            done += read
                            if (total > 0) onProgress(((done * 100) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
                conn.disconnect()
                if (file.length() < 1024 * 100) null else file
            }.getOrNull()
        }

    fun install(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }
    }

    fun openReleasePage(ctx: Context, info: Info) {
        runCatching {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(info.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
