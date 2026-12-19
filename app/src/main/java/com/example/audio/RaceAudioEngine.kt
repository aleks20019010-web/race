package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.ChassisType
import kotlin.math.PI
import kotlin.math.sin

/**
 * Real-time procedural PCM audio synthesizer for engine RPM rumble, nitro jet whoosh,
 * tire slip hiss, and impact SFX (no external sound files required).
 */
class RaceAudioEngine(
    private val chassisType: ChassisType
) {
    @Volatile var rpmFraction: Float = 0.12f
    @Volatile var throttleActive: Boolean = false
    @Volatile var nitroActive: Boolean = false
    @Volatile var wheelSlip: Float = 0f
    @Volatile var paused: Boolean = false
    @Volatile var crashed: Boolean = false
    @Volatile var muted: Boolean = false

    @Volatile private var smashTrigger = 0
    @Volatile private var springTrigger = 0
    @Volatile private var coinTrigger = 0
    @Volatile private var running = false

    private var workerThread: Thread? = null

    fun triggerSmash() {
        smashTrigger++
    }

    fun triggerSpring() {
        springTrigger++
    }

    fun triggerCoin() {
        coinTrigger++
    }

    fun start() {
        if (running) return
        running = true
        val thread = Thread {
            runSynthLoop()
        }.apply {
            name = "HillRushAudioSynth"
            isDaemon = true
            start()
        }
        workerThread = thread
    }

    fun stop() {
        running = false
        workerThread?.interrupt()
        workerThread = null
    }

    private fun runSynthLoop() {
        val sampleRate = 22050
        val chunkFrames = 512
        val minBufBytes = try {
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        } catch (_: Throwable) {
            -1
        }
        if (minBufBytes <= 0) return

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
                .setBufferSizeInBytes(maxOf(minBufBytes, chunkFrames * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            return
        }

        val buffer = ShortArray(chunkFrames)
        var enginePhase = 0.0
        var subPhase = 0.0
        var rotorPhase = 0.0
        var nitroPhase = 0.0
        var smoothRpm = 0.12f
        var smoothNitro = 0f
        var noiseSeed = 0x51A7F31B

        var smashEnv = 0f
        var lastSmash = 0
        var springEnv = 0f
        var springFreq = 260.0
        var springPhase = 0.0
        var lastSpring = 0
        var coinEnv = 0f
        var coinPhase = 0.0
        var lastCoin = 0

        val basePitchHz = when (chassisType) {
            ChassisType.MOTO -> 68f
            ChassisType.QUAD, ChassisType.BUGGY -> 52f
            ChassisType.SUPERCAR, ChassisType.RALLY -> 58f
            ChassisType.BUS, ChassisType.MONSTER -> 36f
            ChassisType.PLANE, ChassisType.HELI -> 44f
            ChassisType.BAJA, ChassisType.LUNAR -> 46f
        }
        val pitchSpanHz = when (chassisType) {
            ChassisType.MOTO -> 148f
            ChassisType.SUPERCAR, ChassisType.RALLY -> 158f
            ChassisType.BUS, ChassisType.MONSTER -> 78f
            else -> 112f
        }
        val isAircraft = chassisType == ChassisType.PLANE || chassisType == ChassisType.HELI

        try {
            track.play()
            while (running && !Thread.currentThread().isInterrupted) {
                if (paused || muted) {
                    buffer.fill(0)
                    track.write(buffer, 0, buffer.size)
                    continue
                }

                val targetRpm = if (crashed) 0.05f else rpmFraction.coerceIn(0.08f, 1.0f)
                val targetNitro = if (!crashed && nitroActive) 1f else 0f
                val sTickSmash = smashTrigger
                if (sTickSmash != lastSmash) {
                    lastSmash = sTickSmash
                    smashEnv = 1.0f
                }
                val sTickSpring = springTrigger
                if (sTickSpring != lastSpring) {
                    lastSpring = sTickSpring
                    springEnv = 0.95f
                    springFreq = 240.0
                }
                val sTickCoin = coinTrigger
                if (sTickCoin != lastCoin) {
                    lastCoin = sTickCoin
                    coinEnv = 0.65f
                    coinPhase = 0.0
                }

                val twoPi = 2.0 * PI
                val invSr = 1.0 / sampleRate.toDouble()

                for (i in 0 until chunkFrames) {
                    smoothRpm += (targetRpm - smoothRpm) * 0.0028f
                    smoothNitro += (targetNitro - smoothNitro) * 0.005f

                    val freq = basePitchHz + smoothRpm * pitchSpanHz + smoothNitro * 24f
                    enginePhase = (enginePhase + twoPi * freq * invSr) % twoPi
                    subPhase = (subPhase + twoPi * (freq * 0.5) * invSr) % twoPi

                    // Pseudo-random white noise for exhaust rasp, nitro jet & tire slip
                    noiseSeed = noiseSeed * 1664525 + 1013904223
                    val white = ((noiseSeed ushr 16) and 0x7FFF) / 16384.0 - 1.0

                    // Engine harmonic wave (fundamental + 2nd + gritty 3rd + sub-bass cylinder pulse)
                    val cylHarmonic = sin(enginePhase) * 0.45 +
                        sin(enginePhase * 2.0) * (0.28 + if (throttleActive) 0.16 else 0.04) +
                        sin(enginePhase * 3.0) * (0.14 + smoothRpm * 0.18) +
                        sin(subPhase) * 0.32

                    var sample = cylHarmonic * (if (crashed) 0.05 else if (throttleActive) 0.34 else 0.18)

                    if (isAircraft) {
                        rotorPhase = (rotorPhase + twoPi * (14.0 + smoothRpm * 24.0) * invSr) % twoPi
                        sample *= 0.72 + 0.28 * sin(rotorPhase)
                    }

                    // Nitro jet turbine whine + high-velocity exhaust hiss
                    if (smoothNitro > 0.01f) {
                        nitroPhase = (nitroPhase + twoPi * (420.0 + smoothRpm * 340.0) * invSr) % twoPi
                        val jetSample = white * 0.24 + sin(nitroPhase) * 0.14
                        sample += jetSample * smoothNitro
                    }

                    // Wheelspin / brake lockup tire scrub hiss
                    val slipAmt = wheelSlip.coerceIn(0f, 1f)
                    if (slipAmt > 0.24f && !crashed) {
                        sample += white * (slipAmt - 0.24f) * 0.14
                    }

                    // Obstacle smash crunch SFX
                    if (smashEnv > 0.005f) {
                        sample += white * smashEnv * 0.55 + sin(subPhase * 0.4) * smashEnv * 0.30
                        smashEnv *= 0.9985f
                    }

                    // Tire spring bounce boing SFX
                    if (springEnv > 0.005f) {
                        springFreq += 0.075
                        springPhase = (springPhase + twoPi * springFreq * invSr) % twoPi
                        sample += sin(springPhase) * springEnv * 0.42
                        springEnv *= 0.9991f
                    }

                    // Coin chime SFX
                    if (coinEnv > 0.005f) {
                        val cFreq = if (coinEnv > 0.38f) 1180.0 else 1560.0
                        coinPhase = (coinPhase + twoPi * cFreq * invSr) % twoPi
                        sample += sin(coinPhase) * coinEnv * 0.25
                        coinEnv *= 0.9982f
                    }

                    val clamped = (sample * 13500.0).coerceIn(-32000.0, 32000.0).toInt().toShort()
                    buffer[i] = clamped
                }
                track.write(buffer, 0, buffer.size)
            }
        } catch (_: Throwable) {
            // Safe fallback if device audio hardware is unavailable
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }
}
