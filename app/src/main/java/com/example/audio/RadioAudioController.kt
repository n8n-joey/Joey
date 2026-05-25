package com.example.audio

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import java.io.File
import java.util.Locale
import java.util.Random

class RadioAudioController(
    private val context: Context,
    private val onInitTtsSuccess: () -> Unit = {}
) {
    private var mediaRecorder: MediaRecorder? = null
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var lastRecordedFile: File? = null

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(Locale.US)
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.e("RadioAudioController", "TTS US Language not supported/missing")
                    } else {
                        isTtsReady = true
                        onInitTtsSuccess()
                    }
                    // Apply a rigid military/synthesized sound profile to the radio reply
                    tts?.setPitch(1.15f)
                    tts?.setSpeechRate(0.92f)
                } else {
                    Log.e("RadioAudioController", "TTS Init Failed with status: $status")
                }
            }
        } catch (e: Exception) {
            Log.e("RadioAudioController", "Failed to construct TextToSpeech", e)
        }
    }

    fun startRecording(): File? {
        try {
            // Stop any ongoing playback
            stopPlayback()

            val cacheDir = context.cacheDir
            lastRecordedFile = File.createTempFile("ptt_rec_", ".amr", cacheDir)

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.AMR_NB)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
            recorder.setOutputFile(lastRecordedFile?.absolutePath)
            recorder.prepare()
            recorder.start()
            mediaRecorder = recorder
            Log.d("RadioAudioController", "Recording started: ${lastRecordedFile?.absolutePath}")
            return lastRecordedFile
        } catch (e: Exception) {
            Log.e("RadioAudioController", "Failed to start recording. Mic might be busy or permission is missing in browser.", e)
            lastRecordedFile = null
            mediaRecorder = null
            return null
        }
    }

    fun stopRecording(): File? {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            Log.e("RadioAudioController", "Error stopping recorder", e)
        }
        mediaRecorder = null
        return lastRecordedFile
    }

    fun playAudioFile(file: File, onComplete: () -> Unit = {}) {
        if (!file.exists()) {
            onComplete()
            return
        }
        try {
            stopPlayback()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    onComplete()
                    stopPlayback()
                }
                start()
            }
        } catch (e: Exception) {
            Log.e("RadioAudioController", "MediaPlayer playback failed", e)
            onComplete()
        }
    }

    fun playAudioPath(path: String, onComplete: () -> Unit = {}) {
        playAudioFile(File(path), onComplete)
    }

    fun stopPlayback() {
        try {
            mediaPlayer?.apply {
                if (isPlaying) {
                    stop()
                }
                release()
            }
        } catch (e: Exception) {
            Log.e("RadioAudioController", "Error stopping playback", e)
        }
        mediaPlayer = null
    }

    fun speakTts(text: String, onComplete: () -> Unit = {}) {
        if (!isTtsReady || tts == null) {
            Log.w("RadioAudioController", "TTS not initialized, fallback immediately")
            onComplete()
            return
        }
        try {
            val utteranceId = "walkie_talkie_tts_${System.currentTimeMillis()}"
            
            // Set listener first
            tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    Handler(Looper.getMainLooper()).post { onComplete() }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    Handler(Looper.getMainLooper()).post { onComplete() }
                }
                override fun onError(utteranceId: String?, errorCode: Int) {
                    Handler(Looper.getMainLooper()).post { onComplete() }
                }
            })

            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e("RadioAudioController", "TTS play failed", e)
            onComplete()
        }
    }

    fun playRogerBeep(onComplete: () -> Unit = {}) {
        // Dynamic generation of walkie talkie double-tonal beep: 880Hz for 80ms, followed by 1050Hz for 100ms
        playDualBeep(880.0, 1050.0, 80, 100, onComplete)
    }

    fun playMicKeyBeep(onComplete: () -> Unit = {}) {
        // Short high-pitch mic-click sound: 1200Hz for 40ms
        playBeep(1200.0, 40, onComplete)
    }

    fun playPipelinedStaticBurst(durationMs: Int, onComplete: () -> Unit = {}) {
        playStaticBurst(durationMs, onComplete)
    }

    private fun playBeep(frequency: Double, durationMs: Int, onComplete: () -> Unit = {}) {
        Thread {
            val sampleRate = 8000
            val numSamples = durationMs * sampleRate / 1000
            val sample = DoubleArray(numSamples)
            val generatedSnd = ShortArray(numSamples)

            for (i in 0 until numSamples) {
                sample[i] = Math.sin(2 * Math.PI * i / (sampleRate / frequency))
            }
            for (i in sample.indices) {
                generatedSnd[i] = (sample[i] * 32767).toInt().toShort()
            }

            try {
                val track = AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    generatedSnd.size * 2,
                    AudioTrack.MODE_STATIC
                )
                track.write(generatedSnd, 0, generatedSnd.size)
                track.play()
                
                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        track.stop()
                        track.release()
                    } catch (e: Exception) {}
                    onComplete()
                }, durationMs.toLong() + 20)
            } catch (e: Exception) {
                Log.e("RadioAudioController", "Static beep failed", e)
                Handler(Looper.getMainLooper()).post { onComplete() }
            }
        }.start()
    }

    private fun playDualBeep(
        freq1: Double,
        freq2: Double,
        dur1: Int,
        dur2: Int,
        onComplete: () -> Unit = {}
    ) {
        Thread {
            val sampleRate = 8000
            val numSamples1 = dur1 * sampleRate / 1000
            val numSamples2 = dur2 * sampleRate / 1000
            val totalSamples = numSamples1 + numSamples2
            val generatedSnd = ShortArray(totalSamples)

            for (i in 0 until numSamples1) {
                val angle = 2 * Math.PI * i / (sampleRate / freq1)
                generatedSnd[i] = (Math.sin(angle) * 20000).toInt().toShort()
            }
            for (i in 0 until numSamples2) {
                val angle = 2 * Math.PI * i / (sampleRate / freq2)
                generatedSnd[numSamples1 + i] = (Math.sin(angle) * 15000).toInt().toShort()
            }

            try {
                val track = AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    generatedSnd.size * 2,
                    AudioTrack.MODE_STATIC
                )
                track.write(generatedSnd, 0, generatedSnd.size)
                track.play()

                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        track.stop()
                        track.release()
                    } catch (e: Exception) {}
                    onComplete()
                }, (dur1 + dur2).toLong() + 20)
            } catch (e: java.lang.Exception) {
                Log.e("RadioAudioController", "Dual beep failed", e)
                Handler(Looper.getMainLooper()).post { onComplete() }
            }
        }.start()
    }

    fun playStaticBurst(durationMs: Int, onComplete: () -> Unit = {}) {
        Thread {
            val sampleRate = 8000
            val numSamples = durationMs * sampleRate / 1000
            val generatedSnd = ShortArray(numSamples)
            val random = Random()

            for (i in 0 until numSamples) {
                // Synthesize custom white-noise statics
                generatedSnd[i] = (random.nextInt(14000) - 7000).toShort()
            }

            try {
                val track = AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    generatedSnd.size * 2,
                    AudioTrack.MODE_STATIC
                )
                track.write(generatedSnd, 0, generatedSnd.size)
                track.play()

                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        track.stop()
                        track.release()
                    } catch (e: Exception) {}
                    onComplete()
                }, durationMs.toLong() + 20)
            } catch (e: Exception) {
                Log.e("RadioAudioController", "Static burst failed", e)
                Handler(Looper.getMainLooper()).post { onComplete() }
            }
        }.start()
    }

    fun release() {
        try {
            stopPlayback()
            mediaRecorder?.release()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.e("RadioAudioController", "Error releasing variables", e)
        }
    }
}
