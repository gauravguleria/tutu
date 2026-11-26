package com.example.tutu

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import java.io.File

/**
 * Listens for the wake word in the background. When it hears it, records one
 * spoken command, runs it, then goes back to waiting.
 */
class VoiceService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var engine: WakeWordEngine? = null
    private var recognizer: SpeechRecognizer? = null
    private var busy = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("Tutu is listening")
            .setContentText("Say the wake word")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        if (!Stats.listening) Stats.begin(this)
        startWakeWord()
        return START_STICKY
    }

    private fun startWakeWord() {
        try {
            if (engine == null) {
                val dir = File(filesDir, "models").apply { mkdirs() }
                val mel = File(dir, "melspectrogram.onnx")
                val emb = File(dir, "embedding_model.onnx")
                copyAsset("models/melspectrogram.onnx", mel)
                copyAsset("models/embedding_model.onnx", emb)
                val wake = File(dir, AppSettings.wakeModel(this))
                if (!wake.exists()) {
                    fail("Wake word ${wake.name} not found. Import it in Settings.")
                    return
                }
                engine = WakeWordEngine(mel, emb, wake) { main.post { onWakeWord() } }
            }
            engine?.start()
            Stats.status = "Listening for wake word"
        } catch (e: Exception) {
            fail("Wake word failed: ${e.message}")
        }
    }

    private fun onWakeWord() {
        if (busy) return
        busy = true
        Stats.status = "Heard wake word, listening for command..."
        // The wake-word engine holds the microphone, so release it before the recognizer starts.
        engine?.stop()
        main.postDelayed({ startRecognizer() }, 300)
    }

    private fun startRecognizer() {
        recognizer?.destroy()
        val rec = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = rec
        rec.setRecognitionListener(object : RecognitionListener {
            private var done = false

            override fun onResults(results: Bundle?) {
                if (done) return
                done = true
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                handleCommand(text)
            }

            override fun onError(error: Int) {
                if (done) return
                done = true
                handleCommand("")
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        rec.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
        )
    }

    private fun handleCommand(text: String) {
        recognizer?.destroy()
        recognizer = null
        Stats.status = when (val cmd = CommandParser.parse(text)) {
            is Command.Call -> Actions.call(this, cmd.name)
            is Command.Navigate -> Actions.navigate(this, cmd.destination)
            is Command.Play -> "Music isn't set up yet"
            Command.OpenMaps -> Actions.openMaps(this)
            Command.Unknown -> if (text.isBlank()) "Didn't hear a command" else "Didn't understand \"$text\""
        }
        busy = false
        main.postDelayed({
            try {
                engine?.start()
                Stats.status = "Listening for wake word"
            } catch (e: Exception) {
                fail("Couldn't resume listening: ${e.message}")
            }
        }, 300)
    }

    private fun fail(message: String) {
        Stats.status = message
        stopSelf()
    }

    private fun copyAsset(assetPath: String, dest: File) {
        if (dest.exists()) return
        assets.open(assetPath).use { input -> dest.outputStream().use { input.copyTo(it) } }
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL, "Voice listening", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        engine?.close()
        engine = null
        recognizer?.destroy()
        recognizer = null
        Stats.end()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "voice"
        private const val NOTIF_ID = 1
    }
}
