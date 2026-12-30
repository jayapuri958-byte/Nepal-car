package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.GameSettings
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Rich procedural AudioTrack sound engine for CAR RACING NEPAL:
 * - Dynamic car engine sound with 5 virtual gears, throttle roar, and reverse whine
 * - Realistic braking tire-scrub/screech hiss when braking while moving
 * - Authentic dual-tone brassy car horn (F4 + A4) that plays whenever pressed/held
 * - Collision crunch / fatal crash burst, coin chime, victory fanfare, button clicks
 * - Himalayan pentatonic background music loop
 */
class SoundEngine {
    private val sampleRate = 22050

    @Volatile private var settings = GameSettings()
    @Volatile private var isRacingActive = false
    @Volatile private var isPaused = false
    @Volatile private var isDestroyed = false
    @Volatile private var engineRpm = 0.14f
    @Volatile private var speedKmh = 0
    @Volatile private var isThrottling = false
    @Volatile private var isBraking = false
    @Volatile private var isReversing = false
    @Volatile private var isHornHeld = false

    @Volatile private var engineTrack: AudioTrack? = null
    @Volatile private var musicTrack: AudioTrack? = null

    private var engineThread: Thread? = null
    private var musicThread: Thread? = null

    fun start() {
        if (engineThread != null) return
        isDestroyed = false
        startEngineLoop()
        startMusicLoop()
    }

    fun updateSettings(next: GameSettings) {
        settings = next
    }

    fun setRacingState(racing: Boolean, paused: Boolean = false) {
        isRacingActive = racing
        isPaused = paused
        if (!racing || paused) {
            isHornHeld = false
        }
    }

    fun updateEngineTelemetry(
        rpmNormalized: Float,
        reversing: Boolean,
        throttling: Boolean = false,
        braking: Boolean = false,
        speedKmh: Int = 0,
    ) {
        engineRpm = rpmNormalized.coerceIn(0.10f, 1.0f)
        isReversing = reversing
        isThrottling = throttling
        isBraking = braking
        this.speedKmh = speedKmh
    }

    fun setHornPressed(pressed: Boolean) {
        isHornHeld = pressed
    }

    fun playHornTap() {
        if (!settings.sfxEnabled || settings.masterVolume <= 0.01f) return
        playOneShot(durationSec = 0.34f) { t, _ ->
            val env = (t / 0.015f).coerceAtMost(1f) * if (t > 0.28f) ((0.34f - t) / 0.06f).coerceIn(0f, 1f) else 1f
            // Authentic dual-tone Nepali/Indian highway car horn (F4 + A4 brassy harmonics)
            val f1 = sin(2.0 * PI * 349.23 * t) + 0.35 * sin(2.0 * PI * 698.46 * t) + 0.16 * sin(2.0 * PI * 1047.69 * t)
            val f2 = sin(2.0 * PI * 440.00 * t) + 0.35 * sin(2.0 * PI * 880.00 * t) + 0.16 * sin(2.0 * PI * 1320.00 * t)
            ((f1 + f2) * 0.24 * env).toFloat()
        }
    }

    fun pauseAll() {
        isPaused = true
        isHornHeld = false
    }

    fun resumeAll() {
        isPaused = false
    }

    fun release() {
        isDestroyed = true
        isHornHeld = false
        runCatching { engineTrack?.stop(); engineTrack?.release() }
        runCatching { musicTrack?.stop(); musicTrack?.release() }
        engineTrack = null
        musicTrack = null
        engineThread = null
        musicThread = null
    }

    fun playButtonClick() {
        if (!settings.sfxEnabled || settings.masterVolume <= 0.01f) return
        playOneShot(durationSec = 0.045f) { t, _ ->
            val env = exp(-t * 95.0).toFloat()
            val tone = sin(2.0 * PI * (1050.0 - 500.0 * t * 14.0) * t).toFloat()
            tone * env * 0.34f
        }
    }

    fun playCoinCollect() {
        if (!settings.sfxEnabled || settings.masterVolume <= 0.01f) return
        playOneShot(durationSec = 0.28f) { t, _ ->
            val env = exp(-t * 11.5).toFloat()
            val freq = if (t < 0.09f) 987.77 else 1318.51
            val s1 = sin(2.0 * PI * freq * t).toFloat()
            val s2 = sin(2.0 * PI * (freq * 2.0) * t).toFloat() * 0.35f
            (s1 + s2) * env * 0.42f
        }
    }

    fun playCollision(fatal: Boolean) {
        if (!settings.sfxEnabled || settings.masterVolume <= 0.01f) return
        val rng = Random(System.nanoTime())
        val dur = if (fatal) 0.72f else 0.36f
        playOneShot(durationSec = dur) { t, _ ->
            val decay = if (fatal) 5.5 else 11.0
            val env = exp(-t * decay).toFloat()
            val thud = sin(2.0 * PI * (95.0 - 48.0 * t) * t).toFloat() * 0.65f
            val noise = (rng.nextFloat() * 2f - 1f) * 0.55f
            val crunch = sin(2.0 * PI * 210.0 * t).toFloat() * if (fatal) 0.35f else 0.18f
            (thud + noise + crunch) * env * if (fatal) 0.78f else 0.62f
        }
    }

    fun playVictoryFanfare() {
        if (!settings.sfxEnabled || settings.masterVolume <= 0.01f) return
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
        playOneShot(durationSec = 0.95f) { t, _ ->
            val idx = (t / 0.20f).toInt().coerceIn(0, notes.lastIndex)
            val localT = t - idx * 0.20f
            val env = exp(-localT * 6.0).toFloat() * (1f - (t / 0.95f).coerceIn(0f, 1f) * 0.25f)
            val f = notes[idx]
            (sin(2.0 * PI * f * t).toFloat() * 0.65f + sin(2.0 * PI * f * 1.5 * t).toFloat() * 0.2f) * env * 0.42f
        }
    }

    private fun playOneShot(durationSec: Float, generator: (Float, Int) -> Float) {
        val vol = settings.masterVolume.coerceIn(0f, 1f)
        thread(start = true, isDaemon = true, name = "NepalSfx") {
            runCatching {
                val count = (sampleRate * durationSec).toInt().coerceAtLeast(256)
                val samples = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toFloat() / sampleRate
                    val v = (generator(t, i) * vol).coerceIn(-0.98f, 0.98f)
                    samples[i] = (v * 32767f).toInt().toShort()
                }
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
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((durationSec * 1000).toLong() + 120L)
                track.stop()
                track.release()
            }
        }
    }

    private fun startEngineLoop() {
        engineThread = thread(start = true, isDaemon = true, name = "NepalEngineAudio") {
            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(2048)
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
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                engineTrack = track
                track.play()

                val buf = ShortArray(512)
                var phase = 0.0
                var revPhase = 0.0
                var hornPhase1 = 0.0
                var hornPhase2 = 0.0
                var brakePhase = 0.0
                var smoothRpm = 0.14f
                var smoothLoad = 0.0f
                val rng = Random(77)

                while (!isDestroyed) {
                    val masterVol = settings.masterVolume
                    val canEngine = isRacingActive && !isPaused && settings.engineSoundEnabled && masterVol > 0.01f
                    val canHorn = isHornHeld && !isPaused && settings.sfxEnabled && masterVol > 0.01f

                    if (!canEngine && !canHorn) {
                        buf.fill(0)
                        track.write(buf, 0, buf.size)
                        Thread.sleep(20)
                        continue
                    }

                    // Realistic 5-gear virtual RPM curve tied to speedKmh
                    val spd = speedKmh.toFloat()
                    val gearedNorm = if (isReversing || spd < 4f) {
                        engineRpm
                    } else {
                        val gearSize = 44f
                        val inGear = ((spd % gearSize) / gearSize)
                        (0.32f + inGear * 0.62f + (spd / 320f) * 0.15f).coerceIn(0.24f, 1.0f)
                    }
                    val targetLoad = if (isThrottling) 1.0f else 0.35f
                    val brakingNow = isBraking && spd > 12f

                    for (i in buf.indices) {
                        var mix = 0f

                        if (canEngine) {
                            smoothRpm += (gearedNorm - smoothRpm) * 0.0055f
                            smoothLoad += (targetLoad - smoothLoad) * 0.008f
                            val baseFreq = 46.0 + smoothRpm * 145.0
                            phase += (2.0 * PI * baseFreq) / sampleRate
                            if (phase > 2.0 * PI * 100.0) phase -= 2.0 * PI * 100.0

                            // Rich 4-cylinder exhaust + acceleration roar harmonics
                            val engineCore = (
                                sin(phase) * 0.44 +
                                    sin(phase * 2.0) * (0.22 + smoothLoad * 0.14) +
                                    sin(phase * 3.0) * (0.10 + smoothLoad * 0.12) +
                                    sin(phase * 0.5) * 0.22
                                ).toFloat()

                            // Slight exhaust crackle/rumble texture under hard throttle
                            val airIntake = if (isThrottling) (rng.nextFloat() * 2f - 1f) * (0.04f + smoothRpm * 0.05f) else 0f
                            var engOut = (engineCore + airIntake) * (0.16f + smoothRpm * 0.22f + smoothLoad * 0.08f)

                            if (isReversing) {
                                revPhase += (2.0 * PI * (310.0 + smoothRpm * 240.0)) / sampleRate
                                engOut += sin(revPhase).toFloat() * 0.09f
                            }

                            // Tire scrub / disc-brake screech when braking at speed
                            if (brakingNow) {
                                brakePhase += (2.0 * PI * 1480.0) / sampleRate
                                val screech = sin(brakePhase).toFloat() * 0.09f + (rng.nextFloat() * 2f - 1f) * 0.08f
                                engOut += screech * (spd / 120f).coerceIn(0.25f, 1.0f)
                            }
                            mix += engOut
                        }

                        // Continuous authentic dual-tone car horn while HORN button is held!
                        if (canHorn) {
                            hornPhase1 += (2.0 * PI * 349.23) / sampleRate
                            hornPhase2 += (2.0 * PI * 440.00) / sampleRate
                            if (hornPhase1 > 2.0 * PI * 100.0) hornPhase1 -= 2.0 * PI * 100.0
                            if (hornPhase2 > 2.0 * PI * 100.0) hornPhase2 -= 2.0 * PI * 100.0
                            val h1 = sin(hornPhase1) + 0.36 * sin(hornPhase1 * 2.0) + 0.16 * sin(hornPhase1 * 3.0)
                            val h2 = sin(hornPhase2) + 0.36 * sin(hornPhase2 * 2.0) + 0.16 * sin(hornPhase2 * 3.0)
                            mix += ((h1 + h2) * 0.24).toFloat()
                        }

                        buf[i] = ((mix * masterVol).coerceIn(-0.96f, 0.96f) * 32767f).toInt().toShort()
                    }
                    track.write(buf, 0, buf.size)
                }
            }
        }
    }

    private fun startMusicLoop() {
        val melody = doubleArrayOf(
            293.66, 329.63, 369.99, 440.00, 369.99, 329.63, 293.66, 220.00,
            293.66, 369.99, 440.00, 587.33, 493.88, 440.00, 369.99, 329.63,
        )
        musicThread = thread(start = true, isDaemon = true, name = "NepalMusicAudio") {
            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(2048)
                val track = AudioTrack.Builder()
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
                musicTrack = track
                track.play()

                val buf = ShortArray(1024)
                val noteDurationSec = 0.42f
                val samplesPerNote = (sampleRate * noteDurationSec).toInt()
                var sampleIdx = 0L

                while (!isDestroyed) {
                    val active = !isPaused && settings.musicEnabled && settings.masterVolume > 0.01f
                    if (!active) {
                        buf.fill(0)
                        track.write(buf, 0, buf.size)
                        Thread.sleep(40)
                        continue
                    }

                    val duck = if (isRacingActive) 0.12f else 0.20f
                    val vol = settings.masterVolume * duck
                    for (i in buf.indices) {
                        val posInLoop = (sampleIdx % (samplesPerNote * melody.size)).toInt()
                        val noteIdx = (posInLoop / samplesPerNote) % melody.size
                        val localSample = posInLoop % samplesPerNote
                        val localT = localSample.toFloat() / sampleRate
                        val freq = melody[noteIdx]
                        val env = exp(-localT * 4.2).toFloat() * (localT / 0.018f).coerceAtMost(1f)
                        val pad = sin(2.0 * PI * 146.83 * (sampleIdx.toDouble() / sampleRate)).toFloat() * 0.28f
                        val lead = (
                            sin(2.0 * PI * freq * localT) * 0.65 +
                                sin(2.0 * PI * freq * 2.0 * localT) * 0.20
                            ).toFloat() * env
                        val pulse = if (noteIdx % 2 == 0) {
                            sin(2.0 * PI * 73.42 * localT).toFloat() * exp(-localT * 14.0).toFloat() * 0.42f
                        } else 0f
                        val out = (lead + pad + pulse) * vol
                        buf[i] = (out.coerceIn(-0.9f, 0.9f) * 32767f).toInt().toShort()
                        sampleIdx++
                    }
                    track.write(buf, 0, buf.size)
                }
            }
        }
    }
}
