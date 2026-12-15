package com.candlefocus.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.candlefocus.core.audio.AmbienceSynth
import com.candlefocus.core.candle.Ambience
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Plays the looping background sound while a candle burns. */
class AmbiencePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val cache = HashMap<Ambience, ShortArray>()
    private var track: AudioTrack? = null
    private var playing: Ambience? = null
    private var job: Job? = null

    fun play(kind: Ambience) {
        if (kind == playing) return
        stop()
        if (kind == Ambience.SILENT) return
        playing = kind
        job = scope.launch {
            val pcm = cache[kind] ?: withContext(Dispatchers.Default) { AmbienceSynth.loop(kind) }.also { cache[kind] = it }
            if (playing != kind) return@launch
            val t = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(AmbienceSynth.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
            }.getOrNull() ?: return@launch
            t.write(pcm, 0, pcm.size)
            t.setLoopPoints(0, pcm.size, -1)
            t.setVolume(0.6f)
            t.play()
            track = t
        }
    }

    fun stop() {
        job?.cancel()
        playing = null
        track?.let { runCatching { it.stop() }; it.release() }
        track = null
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
