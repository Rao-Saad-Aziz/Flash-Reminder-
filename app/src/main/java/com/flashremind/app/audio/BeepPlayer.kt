package com.flashremind.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.flashremind.app.data.Reminder
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight zero-asset sound & vibration engine.
 * Built-in beeps are synthesized as PCM waveforms in memory (0 KB binary assets).
 * System ringtones and user-selected audio files play via MediaPlayer on USAGE_ALARM.
 */
class BeepPlayer(private val context: Context) {

    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    @Synchronized
    fun start(
        soundType: String,
        soundUri: String,
        loop: Boolean,
        vibrate: Boolean = false
    ) {
        stop()

        if (vibrate) {
            startVibration()
        }

        if (soundType == Reminder.SOUND_TYPE_SYSTEM || soundType == Reminder.SOUND_TYPE_CUSTOM) {
            val started = startUriPlayback(soundUri, loop)
            if (started) return
        }

        startBuiltinBeep(soundUri, loop)
    }

    @Synchronized
    fun stop() {
        try {
            audioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }

        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }

        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        } finally {
            vibrator = null
        }
    }

    private fun startUriPlayback(uriString: String, loop: Boolean): Boolean {
        return try {
            val uri = Uri.parse(uriString)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = loop
                prepare()
                start()
            }
            mediaPlayer = player
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun startBuiltinBeep(key: String, loop: Boolean) {
        try {
            val pcm = synthesizePattern(key)
            val byteSize = pcm.size * 2

            val track = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteSize)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                AudioTrack(
                    AudioManager.STREAM_ALARM,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    byteSize,
                    AudioTrack.MODE_STATIC
                )
            }

            track.write(pcm, 0, pcm.size)
            if (loop) {
                track.setLoopPoints(0, pcm.size, -1)
            }
            track.play()
            audioTrack = track
        } catch (_: Exception) {
        }
    }

    private fun startVibration() {
        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vib.hasVibrator()) return
            vibrator = vib

            val pattern = longArrayOf(0, 450, 300, 450, 600)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun synthesizePattern(key: String): ShortArray {
        return when (key) {
            "rapid_pulse" -> {
                val out = ShortArray((SAMPLE_RATE * 0.72).toInt())
                fillTone(out, 0.00, 0.10, 1320.0, 0.85)
                fillTone(out, 0.18, 0.28, 1320.0, 0.85)
                fillTone(out, 0.36, 0.46, 1320.0, 0.85)
                out
            }
            "triple_beep" -> {
                val out = ShortArray((SAMPLE_RATE * 1.15).toInt())
                fillTone(out, 0.00, 0.09, 2000.0, 0.80)
                fillTone(out, 0.16, 0.25, 2000.0, 0.80)
                fillTone(out, 0.32, 0.41, 2000.0, 0.80)
                out
            }
            "siren_alert" -> {
                val total = (SAMPLE_RATE * 1.10).toInt()
                val out = ShortArray(total)
                fillTone(out, 0.00, 0.35, 740.0, 0.85)
                fillTone(out, 0.35, 0.70, 1180.0, 0.85)
                fillTone(out, 0.70, 1.00, 740.0, 0.85)
                out
            }
            "soft_chime" -> {
                val out = ShortArray((SAMPLE_RATE * 1.40).toInt())
                fillTone(out, 0.00, 0.28, 523.25, 0.70) // C5
                fillTone(out, 0.26, 0.56, 659.25, 0.70) // E5
                fillTone(out, 0.54, 0.96, 783.99, 0.75) // G5
                out
            }
            else -> { // classic_beep
                val out = ShortArray((SAMPLE_RATE * 1.05).toInt())
                fillDualTone(out, 0.00, 0.20, 880.0, 1100.0, 0.85)
                fillDualTone(out, 0.32, 0.52, 880.0, 1100.0, 0.85)
                out
            }
        }
    }

    private fun fillTone(
        buffer: ShortArray,
        startSec: Double,
        endSec: Double,
        freqHz: Double,
        volume: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).toInt().coerceIn(0, buffer.size)
        val endIdx = (endSec * SAMPLE_RATE).toInt().coerceIn(0, buffer.size)
        val fadeSamples = (SAMPLE_RATE * 0.012).toInt().coerceAtLeast(1)

        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val remain = endIdx - 1 - i
            val env = when {
                local < fadeSamples -> local.toDouble() / fadeSamples
                remain < fadeSamples -> remain.toDouble() / fadeSamples
                else -> 1.0
            }
            val sample = sin(2.0 * PI * freqHz * i / SAMPLE_RATE) * volume * env
            buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun fillDualTone(
        buffer: ShortArray,
        startSec: Double,
        endSec: Double,
        freq1: Double,
        freq2: Double,
        volume: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).toInt().coerceIn(0, buffer.size)
        val endIdx = (endSec * SAMPLE_RATE).toInt().coerceIn(0, buffer.size)
        val fadeSamples = (SAMPLE_RATE * 0.012).toInt().coerceAtLeast(1)

        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val remain = endIdx - 1 - i
            val env = when {
                local < fadeSamples -> local.toDouble() / fadeSamples
                remain < fadeSamples -> remain.toDouble() / fadeSamples
                else -> 1.0
            }
            val s1 = sin(2.0 * PI * freq1 * i / SAMPLE_RATE)
            val s2 = sin(2.0 * PI * freq2 * i / SAMPLE_RATE)
            val sample = ((s1 + s2) * 0.5) * volume * env
            buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    companion object {
        private const val SAMPLE_RATE = 22050
    }
}
