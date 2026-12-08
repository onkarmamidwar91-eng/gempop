package com.gempop.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Original procedural audio synthesizer using Android AudioTrack.
 * Generates zero-latency crystal SFX and relaxing ambient puzzle background music offline.
 */
class SoundEngine {

    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (value) startMusicIfNeeded() else stopMusic()
        }

    @Volatile
    private var appInForeground: Boolean = true

    private var musicJob: Job? = null

    private val pentatonicHz = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.0, 1046.50, 1174.66)

    fun onForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        if (inForeground && musicEnabled) {
            startMusicIfNeeded()
        } else {
            stopMusic()
        }
    }

    fun playSelect() {
        if (!soundEnabled) return
        playToneAsync(freq = 740.0, durationMs = 70, volume = 0.28f, sweepEnd = 880.0)
    }

    fun playSwap() {
        if (!soundEnabled) return
        playToneAsync(freq = 360.0, durationMs = 110, volume = 0.25f, sweepEnd = 520.0)
    }

    fun playInvalidSwap() {
        if (!soundEnabled) return
        playToneAsync(freq = 280.0, durationMs = 140, volume = 0.26f, sweepEnd = 190.0)
    }

    fun playMatch(comboLevel: Int = 1) {
        if (!soundEnabled) return
        val idx = (comboLevel - 1).coerceIn(0, pentatonicHz.lastIndex)
        val base = pentatonicHz[idx]
        playChordAsync(doubleArrayOf(base, base * 1.25), durationMs = 180, volume = 0.30f)
    }

    fun playSpecialCreate() {
        if (!soundEnabled) return
        playArpeggioAsync(doubleArrayOf(523.25, 659.25, 783.99, 1046.50), stepMs = 55, volume = 0.32f)
    }

    fun playExplosion() {
        if (!soundEnabled) return
        scope.launch {
            val samples = (sampleRate * 0.28).toInt()
            val pcm = ShortArray(samples)
            var phase = 0.0
            for (i in 0 until samples) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 10.0)
                val freq = 140.0 * exp(-t * 4.5) + 42.0
                phase += 2.0 * PI * freq / sampleRate
                val noise = ((i * 1103515245 + 12345) and 0x7FFF) / 32768.0 - 0.5
                val sample = (sin(phase) * 0.7 + noise * 0.3) * env * 0.45
                pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writeStaticPcm(pcm)
        }
    }

    fun playCoin() {
        if (!soundEnabled) return
        playArpeggioAsync(doubleArrayOf(987.77, 1318.51), stepMs = 70, volume = 0.28f)
    }

    fun playVictory() {
        if (!soundEnabled) return
        playArpeggioAsync(doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51), stepMs = 90, volume = 0.34f)
    }

    fun playFailure() {
        if (!soundEnabled) return
        playArpeggioAsync(doubleArrayOf(440.0, 392.0, 349.23, 293.66), stepMs = 130, volume = 0.28f)
    }

    fun playButton() {
        if (!soundEnabled) return
        playToneAsync(freq = 620.0, durationMs = 50, volume = 0.20f, sweepEnd = 700.0)
    }

    private fun startMusicIfNeeded() {
        if (!musicEnabled || !appInForeground) return
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            val melody = doubleArrayOf(
                261.63, 329.63, 392.00, 493.88,
                392.00, 329.63, 293.66, 349.23,
                261.63, 329.63, 392.00, 523.25,
                440.00, 392.00, 329.63, 293.66
            )
            var noteIndex = 0
            while (isActive && musicEnabled && appInForeground) {
                val note = melody[noteIndex % melody.size]
                playAmbientPadNote(note, durationMs = 520, volume = 0.08f)
                noteIndex++
                delay(560)
            }
        }
    }

    private fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    private fun playToneAsync(freq: Double, durationMs: Int, volume: Float, sweepEnd: Double = freq) {
        scope.launch {
            val samples = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
            val pcm = ShortArray(samples)
            var phase = 0.0
            for (i in 0 until samples) {
                val progress = i.toDouble() / samples
                val f = freq + (sweepEnd - freq) * progress
                phase += 2.0 * PI * f / sampleRate
                val env = (1.0 - progress) * exp(-progress * 2.5)
                val v = sin(phase) * env * volume
                pcm[i] = (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writeStaticPcm(pcm)
        }
    }

    private fun playChordAsync(freqs: DoubleArray, durationMs: Int, volume: Float) {
        scope.launch {
            val samples = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
            val pcm = ShortArray(samples)
            for (i in 0 until samples) {
                val t = i.toDouble() / sampleRate
                val progress = i.toDouble() / samples
                val env = exp(-progress * 3.5)
                var sum = 0.0
                for (f in freqs) {
                    sum += sin(2.0 * PI * f * t)
                }
                val v = (sum / freqs.size) * env * volume
                pcm[i] = (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writeStaticPcm(pcm)
        }
    }

    private fun playArpeggioAsync(freqs: DoubleArray, stepMs: Int, volume: Float) {
        scope.launch {
            for (f in freqs) {
                if (!soundEnabled) break
                playToneAsync(f, stepMs + 80, volume)
                delay(stepMs.toLong())
            }
        }
    }

    private fun playAmbientPadNote(freq: Double, durationMs: Int, volume: Float) {
        val samples = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
        val pcm = ShortArray(samples)
        for (i in 0 until samples) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / samples
            val attack = (progress / 0.15).coerceAtMost(1.0)
            val release = ((1.0 - progress) / 0.35).coerceAtMost(1.0)
            val env = minOf(attack, release)
            val wave = sin(2.0 * PI * freq * t) * 0.7 + sin(2.0 * PI * (freq * 0.5) * t) * 0.3
            val v = wave * env * volume
            pcm[i] = (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writeStaticPcm(pcm)
    }

    private fun writeStaticPcm(pcm: ShortArray) {
        runCatching {
            val byteSize = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteSize)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            scope.launch {
                delay((pcm.size * 1000L / sampleRate) + 80L)
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun release() {
        stopMusic()
    }
}
