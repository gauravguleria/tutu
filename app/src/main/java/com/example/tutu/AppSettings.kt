package com.example.tutu

import android.content.Context

/**
 * Saved choices: which command categories are on, which app handles each one,
 * and which wake-word model to listen for.
 */
object AppSettings {
    const val PHONE = "phone"
    const val MAPS = "maps"
    const val MUSIC = "music"

    private const val PREFS = "tutu_settings"
    private const val DEFAULT_WAKE = "tutu.onnx"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(ctx: Context, key: String): Boolean = prefs(ctx).getBoolean("$key.enabled", true)

    fun setEnabled(ctx: Context, key: String, value: Boolean) {
        prefs(ctx).edit().putBoolean("$key.enabled", value).apply()
    }

    /** Package name of the chosen app, or null to use the phone's default. */
    fun app(ctx: Context, key: String): String? = prefs(ctx).getString("$key.pkg", null)

    fun setApp(ctx: Context, key: String, pkg: String?) {
        prefs(ctx).edit().putString("$key.pkg", pkg).apply()
    }

    /** File name of the wake-word model in filesDir/models. */
    fun wakeModel(ctx: Context): String = prefs(ctx).getString("wake.model", DEFAULT_WAKE) ?: DEFAULT_WAKE

    fun setWakeModel(ctx: Context, fileName: String) {
        prefs(ctx).edit().putString("wake.model", fileName).apply()
    }
}
