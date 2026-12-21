package com.declic.app.focus

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

/**
 * Pure procedural PCM brown-noise sample synthesizer (16-bit mono).
 * Uses a leaky random-walk integrator with soft fade-in for gentle, click-free audio
 * and zero binary asset footprint.
 */
class BrownNoiseGenerator(
    private val sampleRate: Int = SAMPLE_RATE,
    seed: Int = 42,
) {
    private val random = Random(seed)
    private var lastOut = 0.0
    private var fadeSamplesElapsed = 0
    private val fadeDurationSamples = (sampleRate * FADE_IN_SECONDS).toInt().coerceAtLeast(1)

    fun resetFade() {
        fadeSamplesElapsed = 0
    }

    fun fillBuffer(buffer: ShortArray) {
        for (i in buffer.indices) {
            val white = random.nextDouble(-1.0, 1.0)
            // Leaky integrator produces -6 dB/octave brownian spectrum
            lastOut = (lastOut + (0.02 * white)) / 1.02
            val clamped = (lastOut * GAIN).coerceIn(-MAX_AMPLITUDE, MAX_AMPLITUDE)

            val fadeFactor = if (fadeSamplesElapsed < fadeDurationSamples) {
                fadeSamplesElapsed++
                fadeSamplesElapsed.toDouble() / fadeDurationSamples.toDouble()
            } else {
                1.0
            }

            buffer[i] = (clamped * fadeFactor * Short.MAX_VALUE).toInt().toShort()
        }
    }

    companion object {
        const val SAMPLE_RATE = 22_050
        private const val GAIN = 2.4
        private const val MAX_AMPLITUDE = 0.55
        private const val FADE_IN_SECONDS = 0.35
    }
}

/**
 * Seamless looping procedural brown noise player via [AudioTrack] that respects Android AudioFocus.
 */
class BrownNoisePlayer(
    context: Context,
) {
    private val audioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val isPlayingFlag = AtomicBoolean(false)
    private var playbackThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null
    private var isDucked = false
    private var resumeOnFocusGain = false

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                stopInternal(abandonFocus = true)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                resumeOnFocusGain = isPlayingFlag.get()
                stopInternal(abandonFocus = false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                isDucked = true
                audioTrack?.setVolume(DUCKED_VOLUME)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                isDucked = false
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    startInternal()
                } else {
                    audioTrack?.setVolume(NORMAL_VOLUME)
                }
            }
        }
    }

    val isPlaying: Boolean
        get() = isPlayingFlag.get()

    @Synchronized
    fun start() {
        if (isPlayingFlag.get()) return
        if (!requestAudioFocus()) return
        startInternal()
    }

    @Synchronized
    fun pause() {
        resumeOnFocusGain = false
        stopInternal(abandonFocus = true)
    }

    @Synchronized
    fun release() {
        resumeOnFocusGain = false
        stopInternal(abandonFocus = true)
    }

    private fun requestAudioFocus(): Boolean {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(audioAttributes)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = request
        return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun startInternal() {
        if (isPlayingFlag.getAndSet(true)) return

        val minBufBytes = AudioTrack.getMinBufferSize(
            BrownNoiseGenerator.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(audioAttributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(BrownNoiseGenerator.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBufBytes * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        track.setVolume(if (isDucked) DUCKED_VOLUME else NORMAL_VOLUME)
        audioTrack = track

        val generator = BrownNoiseGenerator(sampleRate = BrownNoiseGenerator.SAMPLE_RATE)
        generator.resetFade()

        val thread = Thread({
            val samples = ShortArray(CHUNK_SAMPLES)
            try {
                track.play()
                while (isPlayingFlag.get()) {
                    generator.fillBuffer(samples)
                    val written = track.write(samples, 0, samples.size)
                    if (written < 0) break
                }
            } catch (_: IllegalStateException) {
                // Track released cleanly during shutdown
            } finally {
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                        track.flush()
                    }
                    track.release()
                }
            }
        }, "DeclicBrownNoiseThread")

        playbackThread = thread
        thread.start()
    }

    private fun stopInternal(abandonFocus: Boolean) {
        isPlayingFlag.set(false)
        val track = audioTrack
        audioTrack = null
        runCatching { track?.pause() }
        playbackThread?.let { thread ->
            if (Thread.currentThread() != thread) {
                runCatching { thread.join(300L) }
            }
        }
        playbackThread = null

        if (abandonFocus) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            focusRequest = null
        }
    }

    companion object {
        private const val CHUNK_SAMPLES = 2048
        private const val NORMAL_VOLUME = 0.75f
        private const val DUCKED_VOLUME = 0.22f
    }
}
