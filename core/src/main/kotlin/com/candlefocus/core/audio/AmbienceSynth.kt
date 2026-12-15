package com.candlefocus.core.audio

import com.candlefocus.core.candle.Ambience
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Makes the background sounds in code (no audio files to license or ship).
 * Returns a seamless loop of 16-bit mono PCM samples.
 */
object AmbienceSynth {
    const val SAMPLE_RATE = 22_050
    private const val LOOP_SECONDS = 8
    private const val FADE = SAMPLE_RATE / 2

    fun loop(kind: Ambience, seed: Long = 7L): ShortArray {
        if (kind == Ambience.SILENT) return ShortArray(0)
        val n = SAMPLE_RATE * LOOP_SECONDS
        val raw = FloatArray(n + FADE)
        val rnd = Random(seed)
        when (kind) {
            Ambience.CRACKLE -> crackle(raw, rnd)
            Ambience.RAIN -> rain(raw, rnd)
            Ambience.NIGHT -> wind(raw, rnd)
            Ambience.SILENT -> Unit
        }
        // Blend the extra tail into the start so the loop has no click.
        for (i in 0 until FADE) {
            val t = i.toFloat() / FADE
            raw[i] = raw[i] * t + raw[n + i] * (1f - t)
        }
        val peak = (0 until n).maxOf { abs(raw[it]) }.coerceAtLeast(1e-6f)
        val gain = TARGET_PEAK / peak
        return ShortArray(n) { (raw[it] * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort() }
    }

    /** Loudest sample, as a fraction of full scale: quiet on purpose, it is background sound. */
    const val TARGET_PEAK = 0.5f

    private fun crackle(out: FloatArray, rnd: Random) {
        // Soft warm bed (brown noise) ...
        var brown = 0f
        for (i in out.indices) {
            brown = (brown + (rnd.nextFloat() * 2f - 1f) * 0.02f) * 0.995f
            out[i] = brown * 0.6f
        }
        // ... plus little pops of burning wick, about 4 a second, some in quick pairs.
        var i = 0
        while (i < out.size) {
            i += (SAMPLE_RATE * (0.05f + rnd.nextFloat() * 0.45f)).toInt()
            val amp = 0.15f + rnd.nextFloat() * 0.85f
            val len = (SAMPLE_RATE * (0.004f + rnd.nextFloat() * 0.02f)).toInt()
            var lp = 0f
            for (k in 0 until len) {
                val idx = i + k
                if (idx >= out.size) break
                lp += ((rnd.nextFloat() * 2f - 1f) - lp) * 0.55f
                out[idx] += lp * amp * exp(-6f * k / len)
            }
        }
    }

    private fun rain(out: FloatArray, rnd: Random) {
        var lp1 = 0f
        var lp2 = 0f
        for (i in out.indices) {
            val white = rnd.nextFloat() * 2f - 1f
            lp1 += (white - lp1) * 0.35f
            lp2 += (lp1 - lp2) * 0.5f
            out[i] = lp2 * 0.5f
        }
        // Separate drops hitting a window.
        repeat(out.size / SAMPLE_RATE * 25) {
            val at = rnd.nextInt(out.size)
            val freq = 1800f + rnd.nextFloat() * 2500f
            val len = SAMPLE_RATE / 80
            val amp = 0.05f + rnd.nextFloat() * 0.15f
            for (k in 0 until len) {
                val idx = at + k
                if (idx >= out.size) break
                out[idx] += sin(2f * PI.toFloat() * freq * k / SAMPLE_RATE) * amp * exp(-8f * k / len)
            }
        }
    }

    private fun wind(out: FloatArray, rnd: Random) {
        var brown = 0f
        val p1 = rnd.nextFloat() * 6f
        val p2 = rnd.nextFloat() * 6f
        for (i in out.indices) {
            brown = (brown + (rnd.nextFloat() * 2f - 1f) * 0.03f) * 0.997f
            val t = i.toFloat() / SAMPLE_RATE
            // Slow gusts: two waves that never line up exactly.
            val gust = 0.55f + 0.3f * sin(2f * PI.toFloat() * t / 4f + p1) + 0.15f * sin(2f * PI.toFloat() * t / 2.6f + p2)
            out[i] = brown * gust
        }
    }
}
