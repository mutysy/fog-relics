package com.example.fogrelics

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val prefs by lazy { getSharedPreferences("game_update", MODE_PRIVATE) }

    // 发布时替换为你自己的 HTTPS 更新清单地址。
    private val manifestUrl = "https://YOUR-DOMAIN.example/fog-relics/manifest.json"
    private val appVersion = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
             View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)

        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.settings.allowContentAccess = false
        web.settings.allowFileAccessFromFileURLs = false
        web.settings.allowUniversalAccessFromFileURLs = false
        web.settings.mediaPlaybackRequiresUserGesture = true
        web.webChromeClient = WebChromeClient()
        web.webViewClient = WebViewClient()
        setContentView(web)
        loadActiveGame()
        checkForUpdate()
    }

    private fun loadActiveGame() {
        val active = prefs.getString("active_dir", null)?.let { File(filesDir, it) }
        val updatedIndex = active?.let { File(it, "www/index.html") }
        if (updatedIndex != null && updatedIndex.isFile) {
            web.loadUrl("file://${updatedIndex.absolutePath}")
        } else {
            web.loadUrl("file:///android_asset/www/index.html")
        }
    }

    private fun checkForUpdate() {
        thread {
            try {
                val conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 12000
                    requestMethod = "GET"
                }
                if (conn.responseCode !in 200..299) throw Exception("更新服务器响应 ${conn.responseCode}")
                val manifest = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                conn.disconnect()
                val version = manifest.getString("version")
                val minApp = manifest.optInt("minAppVersion", 1)
                if (minApp > appVersion) {
                    runOnUiThread { showMessage("游戏需要新版安装包，请更新 APK 后再继续。") }
                    return@thread
                }
                if (version == prefs.getString("active_version", "bundled")) return@thread

                val packageUrl = manifest.getString("packageUrl")
                val expectedHash = manifest.getString("sha256").lowercase()
                val staging = File(cacheDir, "game-update.zip")
                download(packageUrl, staging)
                if (sha256(staging) != expectedHash) throw Exception("更新包校验失败")
                val destName = "game_$version"
                val dest = File(filesDir, destName)
                val temp = File(filesDir, "${destName}_staging")
                deleteRecursively(temp)
                temp.mkdirs()
                unzipSafely(staging, temp)
                if (!File(temp, "www/index.html").isFile) throw Exception("更新包缺少 www/index.html")
                deleteRecursively(dest)
                if (!temp.renameTo(dest)) throw Exception("无法安装更新文件")
                prefs.edit().putString("active_dir", destName).putString("active_version", version).apply()
                runOnUiThread {
                    Toast.makeText(this, "游戏已更新至 $version", Toast.LENGTH_LONG).show()
                    loadActiveGame()
                }
            } catch (_: java.net.UnknownHostException) {
                // 离线时继续使用已安装的游戏版本。
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "检查更新失败，继续使用当前版本", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    private fun download(url: String, target: File) {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 30000
            instanceFollowRedirects = true
        }
        if (c.responseCode !in 200..299) throw Exception("下载失败")
        c.inputStream.use { input -> FileOutputStream(target).use { output -> input.copyTo(output) } }
        c.disconnect()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun unzipSafely(zip: File, target: File) {
        ZipInputStream(BufferedInputStream(zip.inputStream())).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val out = File(target, entry.name)
                val root = target.canonicalPath + File.separator
                if (!out.canonicalPath.startsWith(root)) throw Exception("更新包路径非法")
                if (entry.isDirectory) out.mkdirs() else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { zis.copyTo(it) }
                }
                zis.closeEntry()
            }
        }
    }

    private fun deleteRecursively(file: File) {
        if (file.isDirectory) file.listFiles()?.forEach { deleteRecursively(it) }
        file.delete()
    }

    private fun showMessage(message: String) {
        AlertDialog.Builder(this).setMessage(message).setPositiveButton("知道了", null).show()
    }

    override fun onBackPressed() {
        // 游戏内使用触屏控件；避免误触退出。
        Toast.makeText(this, "使用游戏内操作继续冒险", Toast.LENGTH_SHORT).show()
    }
}
