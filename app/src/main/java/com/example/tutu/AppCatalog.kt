package com.example.tutu

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore

/**
 * Lists only the installed apps that can handle each category, so the
 * Settings dropdowns never offer an app that would fail.
 */
object AppCatalog {
    data class AppOption(val pkg: String, val label: String)

    fun options(ctx: Context, key: String): List<AppOption> {
        val pm = ctx.packageManager
        val probe = when (key) {
            AppSettings.PHONE -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:0"))
            AppSettings.MAPS -> Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=a"))
            AppSettings.MUSIC -> Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                .putExtra(SearchManager.QUERY, "test")
            else -> return emptyList()
        }
        return pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            .map { AppOption(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }
}
