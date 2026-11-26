package com.example.tutu

import android.content.Context
import android.os.BatteryManager
import android.os.Process
import android.os.SystemClock

/**
 * Tracks how long listening has run, the battery change over that time,
 * and the app's CPU time. Android does not give normal apps the exact
 * per-app battery figure, so the Settings > Battery page remains the reference.
 */
object Stats {
    @Volatile var listening = false
    @Volatile var status = "Idle"
    var startedMs = 0L
    var startLevel = -1
    var startCpuMs = 0L

    fun begin(ctx: Context) {
        listening = true
        startedMs = SystemClock.elapsedRealtime()
        startLevel = batteryLevel(ctx)
        startCpuMs = Process.getElapsedCpuTime()
    }

    fun end() {
        listening = false
        status = "Stopped"
    }

    fun batteryLevel(ctx: Context): Int {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    fun cpuMs(): Long = Process.getElapsedCpuTime()
}
