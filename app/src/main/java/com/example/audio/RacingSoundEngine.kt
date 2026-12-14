package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * Real-time procedural engine & nitro synthesizer using Android AudioTrack.
 * Generates smooth low-latency harmonic engine tone responsive to speed, RPM, and nitro boost.
 */
class RacingSoundEngine {
    @Volatile
    private var running = false

    @Volatile
    private var enabled = true

    @Volatile
    private var speedRatio = 0f // 0..1

    @Volatile
    private var nitroActive = false

    private var workerThread: Thread? = null

    fun setEnabled(isEnabled: Boolean) {
        enabled = isEnabled
    }

    fun updateTelemetry(speedKmh: Float, maxSpeedKmh: Float, isNitro: Boolean) {
        speedRatio = (speedKmh / maxSpeedKmh.coerceAtLeast(100f)).coerceIn(0f, 1.25f)
        nitroActive = isNitro
    }

    fun start() {
        if (running) return
        running = true
        workerThread = Thread({
            val sampleRate = 22050
            val bufferSamples = 512
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(bufferSamples * 2)

            val track = try {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                running = false
                return@Thread
            }

            val pcm = ShortArray(bufferSamples)
            var phase1 = 0.0
            var phase2 = 0.0
            var phaseNitro = 0.0

            try {
                track.play()
                while (running) {
                    if (!enabled) {
                        pcm.fill(0)
                        track.write(pcm, 0, pcm.size)
                        Thread.sleep(20)
                        continue
                    }

                    // Gear simulation (5 gears) for authentic RPM climbs
                    val gearCycle = ((speedRatio * 4.2f) % 1f)
                    val rpm = 0.25f + 0.5f * speedRatio + 0.35f * gearCycle
                    val baseFreq = 52.0 + rpm * 135.0 + if (nitroActive) 45.0 else 0.0
                    val amp = 0.14 + 0.14 * speedRatio.coerceAtMost(1f)

                    for (i in pcm.indices) {
                        phase1 += 2.0 * PI * baseFreq / sampleRate
                        phase2 += 2.0 * PI * (baseFreq * 2.01) / sampleRate
                        phaseNitro += 2.0 * PI * 420.0 / sampleRate
                        if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                        if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI
                        if (phaseNitro > 2.0 * PI) phaseNitro -= 2.0 * PI

                        var sample = sin(phase1) * 0.65 + sin(phase2) * 0.35
                        if (nitroActive) {
                            sample += sin(phaseNitro) * 0.22
                        }
                        pcm[i] = (sample * amp * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
                track.stop()
            } catch (_: Exception) {
            } finally {
                runCatching { track.release() }
            }
        }, "RacingSoundEngine").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        workerThread?.interrupt()
        workerThread = null
    }
}
