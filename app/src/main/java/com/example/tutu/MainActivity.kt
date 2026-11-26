package com.example.tutu

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var statusText: TextView
    private lateinit var statsText: TextView

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result[Manifest.permission.RECORD_AUDIO] == true) {
                startVoice()
            } else {
                Stats.status = "Microphone permission is required"
                render()
            }
        }

    private val refresher = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.statusText)
        statsText = findViewById(R.id.statsText)

        findViewById<Button>(R.id.startButton).setOnClickListener { requestAndStart() }
        findViewById<Button>(R.id.stopButton).setOnClickListener {
            stopService(Intent(this, VoiceService::class.java))
            Stats.end()
            render()
        }
        findViewById<Button>(R.id.settingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.updateButton).setOnClickListener {
            Stats.status = "Checking for update..."
            render()
            Updater.check(this) { message ->
                Stats.status = message
                render()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresher)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refresher)
    }

    private fun requestAndStart() {
        val needed = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= 33) needed += Manifest.permission.POST_NOTIFICATIONS
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) startVoice() else permissionLauncher.launch(missing.toTypedArray())
    }

    private fun startVoice() {
        ContextCompat.startForegroundService(this, Intent(this, VoiceService::class.java))
    }

    private fun render() {
        statusText.text = "Status: ${Stats.status}"
        if (!Stats.listening) {
            statsText.text = "Battery use: start listening to measure."
            return
        }
        val now = SystemClock.elapsedRealtime()
        val elapsedMs = (now - Stats.startedMs).coerceAtLeast(1L)
        val nowLevel = Stats.batteryLevel(this)
        val cpuMs = Process.getElapsedCpuTime() - Stats.startCpuMs
        val cpuPct = cpuMs * 100.0 / elapsedMs

        val batteryLine = if (Stats.startLevel < 0 || nowLevel < 0) {
            "Battery level not reported by this phone."
        } else {
            "Battery ${Stats.startLevel}% → $nowLevel% (${Stats.startLevel - nowLevel} points used)"
        }
        statsText.text = "Listening for ${"%.0f".format(elapsedMs / 60000.0)} min\n" +
            "$batteryLine\n" +
            "App CPU time: ${"%.2f".format(cpuPct)}% of listening time\n" +
            "Exact per-app battery: Settings › Battery › App usage."
    }
}
