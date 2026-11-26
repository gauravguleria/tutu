package com.example.tutu

import android.Manifest
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.MediaStore
import androidx.core.content.ContextCompat

/**
 * Each action is sent to the app chosen in Settings. If the category is turned
 * off, nothing is started. If no app is chosen, the phone's default is used.
 */
object Actions {
    private const val MAPS_DEFAULT = "com.google.android.apps.maps"

    fun call(ctx: Context, name: String): String {
        if (!AppSettings.enabled(ctx, AppSettings.PHONE)) return "Phone calls are turned off in settings"
        val number = findNumber(ctx, name) ?: return "No contact matches \"$name\""
        // ACTION_CALL places the call directly (needs CALL_PHONE); ACTION_DIAL only opens the dialer.
        val action = if (granted(ctx, Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (launch(ctx, intent, AppSettings.app(ctx, AppSettings.PHONE))) "Calling $name"
        else "Couldn't start the call"
    }

    fun navigate(ctx: Context, destination: String): String {
        if (!AppSettings.enabled(ctx, AppSettings.MAPS)) return "Maps is turned off in settings"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(destination)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (launch(ctx, intent, AppSettings.app(ctx, AppSettings.MAPS))) "Navigating to $destination"
        else "No maps app found"
    }

    fun openMaps(ctx: Context): String {
        if (!AppSettings.enabled(ctx, AppSettings.MAPS)) return "Maps is turned off in settings"
        val pkg = AppSettings.app(ctx, AppSettings.MAPS) ?: MAPS_DEFAULT
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return "No maps app found"
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "Opening Maps"
    }

    fun play(ctx: Context, query: String): String {
        if (!AppSettings.enabled(ctx, AppSettings.MUSIC)) return "Music is turned off in settings"
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(MediaStore.EXTRA_MEDIA_TITLE, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (launch(ctx, intent, AppSettings.app(ctx, AppSettings.MUSIC))) "Playing $query"
        else "No music app found"
    }

    fun findNumber(ctx: Context, name: String): String? {
        if (!granted(ctx, Manifest.permission.READ_CONTACTS)) return null
        ctx.contentResolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.NUMBER),
            "${Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"),
            null
        )?.use {
            if (it.moveToFirst()) return it.getString(0)
        }
        return null
    }

    /** Starts the intent in the chosen app; if that fails, tries any app that handles it. */
    private fun launch(ctx: Context, intent: Intent, pkg: String?): Boolean {
        if (pkg != null) {
            try {
                ctx.startActivity(Intent(intent).setPackage(pkg))
                return true
            } catch (e: Exception) {
                // chosen app missing or refused it; fall through to the default
            }
        }
        return try {
            ctx.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun granted(ctx: Context, permission: String) =
        ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED
}
