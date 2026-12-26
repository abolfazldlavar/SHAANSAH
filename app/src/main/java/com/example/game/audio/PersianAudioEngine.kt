package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.engine.SoundEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline procedural Ancient Persian audio engine.
 * Synthesizes Dastgah-inspired plucked santur/tar melodies + soft daf rhythm
 * and crisp combat/construction sound effects directly via Android AudioTrack.
 */
class PersianAudioEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var musicJob: Job? = null

    @Volatile var musicEnabled: Boolean = true
    @Volatile var sfxEnabled: Boolean = true
    @Volatile var musicVolume: Float = 0.45f
    @Volatile var sfxVolume: Float = 0.7f
    @Volatile private var isPaused: Boolean = false

    // Dastgah Chahargah / Hijaz inspired Persian scale (Hz)
    private val scaleHz = doubleArrayOf(
        146.83, // D3 drone
        220.00, // A3
        293.66, // D4
        311.13, // Eb4
        369.99, // F#4
        392.00, // G4
        440.00, // A4
        466.16, // Bb4
        554.37, // C#5
        587.33  // D5
    )

    private val melodyPattern = intArrayOf(
        2, 4, 5, 6, 5, 4, 3, 2,
        2, 5, 6, 7, 6, 5, 4, 2,
        4, 6, 8, 9, 8, 6, 5, 4,
        5, 4, 3, 2, 1, 2, 4, 2
    )

    fun startMusic() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.play()
                val noteSamples = (sampleRate * 0.48).toInt()
                val buffer = ShortArray(noteSamples)
                var step = 0
                while (isActive) {
                    if (!musicEnabled || isPaused) {
                        buffer.fill(0)
                        track.write(buffer, 0, buffer.size)
                        continue
                    }
                    val noteIdx = melodyPattern[step % melodyPattern.size]
                    val freq = scaleHz[noteIdx]
                    val droneFreq = if ((step / 8) % 2 == 0) scaleHz[0] else scaleHz[1]
                    val isDafAccent = (step % 4 == 0) || (step % 4 == 3)
                    val vol = musicVolume.coerceIn(0f, 1f) * 0.30

                    for (i in 0 until noteSamples) {
                        val t = i.toDouble() / sampleRate
                        // Plucked santur timbre (fundamental + bright harmonic + fast decay)
                        val env = exp(-t * 5.2) * (1.0 - exp(-t * 95.0))
                        val santur = (sin(2.0 * PI * freq * t) + 0.35 * sin(4.0 * PI * freq * t) + 0.14 * sin(6.0 * PI * freq * t)) * env

                        // Soft sustained tanbur drone
                        val drone = sin(2.0 * PI * droneFreq * t) * 0.18

                        // Soft daf frame drum pulse
                        val daf = if (isDafAccent && t < 0.18) {
                            val dEnv = exp(-t * 22.0)
                            val dFreq = 95.0 * exp(-t * 8.0) + 52.0
                            sin(2.0 * PI * dFreq * t) * dEnv * 0.42
                        } else 0.0

                        val sample = ((santur * 0.72 + drone + daf) * vol * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[i] = sample.toShort()
                    }
                    track.write(buffer, 0, buffer.size)
                    step++
                }
            } catch (_: Throwable) {
                // Safe silent stop on audio teardown
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
    }

    fun playSfx(event: SoundEvent) {
        if (!sfxEnabled || isPaused) return
        val vol = sfxVolume.coerceIn(0f, 1f)
        scope.launch {
            val samples = when (event) {
                SoundEvent.BUILD_START -> synthHammer(vol)
                SoundEvent.BUILD_DONE -> synthChime(vol, 523.25, 659.25)
                SoundEvent.SWORD_HIT -> synthSwordClang(vol)
                SoundEvent.BOW_SHOT -> synthBowTwang(vol)
                SoundEvent.HORSE_TRAIN -> synthHorseCall(vol)
                SoundEvent.ELEPHANT_TRUMPET -> synthElephantTrumpet(vol)
                SoundEvent.BUILDING_DESTROY -> synthRumble(vol)
                SoundEvent.VILLAGE_CAPTURE -> synthFanfare(vol)
                SoundEvent.RAID_HORN -> synthWarHorn(vol)
                SoundEvent.VICTORY -> synthFanfare(vol)
                SoundEvent.DEFEAT -> synthWarHorn(vol, lower = true)
                SoundEvent.UI_CLICK -> synthClick(vol)
                SoundEvent.ERROR -> synthError(vol)
            }
            playPcmOneShot(samples)
        }
    }

    private fun playPcmOneShot(pcm: ShortArray) {
        runCatching {
            val byteSize = (pcm.size * 2).coerceAtLeast(1024)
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
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(((pcm.size * 1000L) / sampleRate) + 40L)
            track.stop()
            track.release()
        }
    }

    private fun synthHammer(vol: Float): ShortArray {
        val n = (sampleRate * 0.16).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 28.0)
            val v = (sin(2 * PI * 140 * t) * 0.7 + (Random.nextDouble() - 0.5) * 0.35) * env * vol * 0.55
            (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthSwordClang(vol: Float): ShortArray {
        val n = (sampleRate * 0.14).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 26.0)
            val metal = sin(2 * PI * 1480 * t) * 0.35 + sin(2 * PI * 2140 * t) * 0.25 + (Random.nextDouble() - 0.5) * 0.4
            (metal * env * vol * 0.38 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthBowTwang(vol: Float): ShortArray {
        val n = (sampleRate * 0.12).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 32.0)
            val f = 420.0 - t * 900.0
            val v = (sin(2 * PI * f * t) + (Random.nextDouble() - 0.5) * 0.2) * env * vol * 0.32
            (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthHorseCall(vol: Float): ShortArray {
        val n = (sampleRate * 0.34).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 4.5) * (1 - exp(-t * 40.0))
            val vib = sin(2 * PI * 18.0 * t) * 45.0
            val f = 680.0 - t * 500.0 + vib
            (sin(2 * PI * f * t) * env * vol * 0.32 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthElephantTrumpet(vol: Float): ShortArray {
        val n = (sampleRate * 0.48).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 3.0) * (1 - exp(-t * 25.0))
            val f = 260.0 + sin(2 * PI * 3.0 * t) * 60.0
            val v = (sin(2 * PI * f * t) + 0.5 * sin(4 * PI * f * t) + 0.3 * sin(6 * PI * f * t)) * 0.45 * env * vol
            (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthRumble(vol: Float): ShortArray {
        val n = (sampleRate * 0.42).toInt()
        var lp = 0.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 5.0)
            lp = lp * 0.85 + (Random.nextDouble() - 0.5) * 0.3
            val v = (lp * 1.4 + sin(2 * PI * 68 * t) * 0.4) * env * vol * 0.6
            (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthWarHorn(vol: Float, lower: Boolean = false): ShortArray {
        val n = (sampleRate * 0.72).toInt()
        val base = if (lower) 110.0 else 155.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = (1 - exp(-t * 10.0)) * exp(-t * 2.2)
            val v = (sin(2 * PI * base * t) + 0.45 * sin(4 * PI * base * t) + 0.25 * sin(6 * PI * base * t)) * env * vol * 0.38
            (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthChime(vol: Float, f1: Double, f2: Double): ShortArray {
        val n = (sampleRate * 0.32).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val freq = if (t < 0.14) f1 else f2
            val env = exp(-t * 7.0)
            (sin(2 * PI * freq * t) * env * vol * 0.35 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthFanfare(vol: Float): ShortArray {
        val notes = doubleArrayOf(293.66, 369.99, 440.0, 587.33)
        val n = (sampleRate * 0.68).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val idx = (t / 0.16).toInt().coerceIn(0, notes.lastIndex)
            val env = exp(-((t % 0.16)) * 6.0)
            val v = (sin(2 * PI * notes[idx] * t) + 0.3 * sin(4 * PI * notes[idx] * t)) * env * vol * 0.38
            (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthClick(vol: Float): ShortArray {
        val n = (sampleRate * 0.045).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 75.0)
            (sin(2 * PI * 760 * t) * env * vol * 0.28 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthError(vol: Float): ShortArray {
        val n = (sampleRate * 0.18).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val f = if (t < 0.09) 220.0 else 170.0
            val env = exp(-t * 14.0)
            (sin(2 * PI * f * t) * env * vol * 0.32 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun release() {
        musicJob?.cancel()
        scope.cancel()
    }
}
