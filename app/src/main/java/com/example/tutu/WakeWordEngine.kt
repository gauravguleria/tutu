package com.example.tutu

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.nio.FloatBuffer

/**
 * Wake-word detection with openWakeWord's pipeline, run on the phone:
 * 16 kHz audio -> melspectrogram model -> embedding model -> wake-word model.
 * Window sizes follow openWakeWord's defaults: 1280-sample chunks (80 ms),
 * 76 mel frames per embedding, 16 embeddings per wake-word score.
 */
class WakeWordEngine(
    melFile: File,
    embFile: File,
    wakeFile: File,
    private val threshold: Float = 0.5f,
    private val onDetected: () -> Unit
) {
    private val env = OrtEnvironment.getEnvironment()
    private val melSession: OrtSession = env.createSession(melFile.absolutePath)
    private val embSession: OrtSession = env.createSession(embFile.absolutePath)
    private val wakeSession: OrtSession = env.createSession(wakeFile.absolutePath)

    private val chunk = 1280
    private val melFrames = ArrayList<FloatArray>()   // each frame has 32 values
    private val embeddings = ArrayList<FloatArray>()  // each embedding has 96 values
    private var lastFireMs = 0L

    @Volatile private var running = false
    private var thread: Thread? = null
    private var recorder: AudioRecord? = null

    @SuppressLint("MissingPermission") // RECORD_AUDIO is requested by the UI before the service starts
    fun start() {
        if (running) return
        val minBuf = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, chunk * 2 * 4)
        )
        recorder = rec
        running = true
        rec.startRecording()
        thread = Thread {
            val buf = ShortArray(chunk)
            while (running) {
                var read = 0
                while (read < chunk && running) {
                    val n = rec.read(buf, read, chunk - read)
                    if (n <= 0) break
                    read += n
                }
                if (read == chunk) processChunk(buf)
            }
        }.also { it.start() }
    }

    fun stop() {
        running = false
        thread?.join(1000)
        thread = null
        recorder?.stop()
        recorder?.release()
        recorder = null
        melFrames.clear()
        embeddings.clear()
    }

    fun close() {
        stop()
        melSession.close()
        embSession.close()
        wakeSession.close()
    }

    private fun processChunk(samples: ShortArray) {
        val pcm = FloatArray(chunk) { samples[it].toFloat() }
        val mel = run(melSession, pcm, longArrayOf(1, chunk.toLong()))
        // openWakeWord rescales the melspectrogram as x / 10 + 2.
        for (f in 0 until mel.size / 32) {
            melFrames.add(FloatArray(32) { mel[f * 32 + it] / 10f + 2f })
        }

        while (melFrames.size >= 76) {
            val flat = FloatArray(76 * 32)
            for (i in 0 until 76) melFrames[i].copyInto(flat, i * 32)
            embeddings.add(run(embSession, flat, longArrayOf(1, 76, 32, 1)))
            if (embeddings.size > 16) embeddings.removeAt(0)
            repeat(8) { melFrames.removeAt(0) }
        }

        if (embeddings.size == 16) {
            val flat = FloatArray(16 * 96)
            for (i in 0 until 16) embeddings[i].copyInto(flat, i * 96)
            val score = run(wakeSession, flat, longArrayOf(1, 16, 96))[0]
            val now = System.currentTimeMillis()
            if (score >= threshold && now - lastFireMs > 2000) {
                lastFireMs = now
                onDetected()
            }
        }
    }

    private fun run(session: OrtSession, data: FloatArray, shape: LongArray): FloatArray {
        OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape).use { input ->
            session.run(mapOf(session.inputNames.first() to input)).use { result ->
                val fb = (result.get(0) as OnnxTensor).floatBuffer
                return FloatArray(fb.remaining()).also { fb.get(it) }
            }
        }
    }
}
