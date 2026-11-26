package com.example.tutu

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks the latest GitHub Release. If it is newer than this app, downloads its
 * APK and opens Android's installer. The repo must be public for this to work
 * without a login.
 */
object Updater {
    private val main = Handler(Looper.getMainLooper())

    fun check(ctx: Context, onStatus: (String) -> Unit) {
        val app = ctx.applicationContext
        Thread {
            fun say(s: String) = main.post { onStatus(s) }
            try {
                val conn = URL("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
                    .openConnection() as HttpURLConnection
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                if (conn.responseCode != 200) {
                    say("Update check failed (HTTP ${conn.responseCode})")
                    return@Thread
                }
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val latest = json.getString("tag_name").removePrefix("v")
                if (latest == BuildConfig.VERSION_NAME) {
                    say("Up to date (version $latest)")
                    return@Thread
                }

                val assets = json.getJSONArray("assets")
                var apkUrl: String? = null
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.getString("name").endsWith(".apk")) {
                        apkUrl = asset.getString("browser_download_url")
                        break
                    }
                }
                if (apkUrl == null) {
                    say("Release $latest has no APK attached")
                    return@Thread
                }

                say("Downloading version $latest...")
                val apk = File(app.cacheDir, "update.apk")
                URL(apkUrl).openStream().use { input -> apk.outputStream().use { input.copyTo(it) } }
                main.post { install(app, apk, onStatus) }
            } catch (e: Exception) {
                say("Update failed: ${e.message}")
            }
        }.start()
    }

    private fun install(ctx: Context, apk: File, onStatus: (String) -> Unit) {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            onStatus("Allow installs from Tutu, then tap Check for update again")
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        onStatus("Opened the installer")
    }
}
