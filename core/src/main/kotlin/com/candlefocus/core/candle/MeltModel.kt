package com.candlefocus.core.candle

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * One wax drip running down the front of the candle.
 *
 * All lengths are fractions of the candle's starting height (1.0 = full candle),
 * measured from the base. [x] is across the visible face: -1 = left edge, 1 = right edge.
 */
data class Drip(
    val x: Float,
    /** Burn progress (0..1) when the drip starts to run. */
    val bornAt: Float,
    /** How far it can run, as a fraction of the starting height. */
    val maxLength: Float,
    /** Width of the drip as a fraction of the candle's width. */
    val width: Float,
)

/** A drip as it looks right now: where it hangs and how wide its tip is. */
data class VisibleDrip(
    val x: Float,
    /** Top of the drip (fraction of starting height, from the base). Never above the current wax top. */
    val top: Float,
    /** Bottom tip of the drip. */
    val bottom: Float,
    val width: Float,
    /** 0..1, how fresh it is: fresh drips look glossier and lighter. */
    val freshness: Float,
    /** 0..1: drips fade in as they form and fade out as the top melts past them (no popping). */
    val alpha: Float = 1f,
)

/** The shape of the candle at one moment of the burn. Draw code only reads this. */
data class MeltState(
    val progress: Float,
    /** Height of the wax body (fraction of the starting height). */
    val height: Float,
    /** Width of the liquid pool on top, as a fraction of the candle width (0..1). */
    val poolWidth: Float,
    /** How much the outer rim stands above the pool (tunnel effect), fraction of starting height. */
    val rim: Float,
    /** Visible wick length above the wax, fraction of starting height. */
    val wick: Float,
    /** Flame size multiplier: grows when lit, sputters and shrinks at the very end. */
    val flame: Float,
    val drips: List<VisibleDrip>,
    /** Size of the wax puddle collected at the base, 0..1. */
    val basePuddle: Float,
    /** Jar candles only: how sooty the glass is, 0..1. */
    val soot: Float,
    /** How rounded the top edge has become, 0..1 (sharp new candle → soft, slumped shoulder). */
    val shoulder: Float = 0f,
)

/**
 * How a candle melts. Pure math so the Android app and the browser preview look the same
 * and the result is unit tested.
 *
 * Each candle gets its own [seed] (for example the session start time), so drips land in
 * different places every session but stay the same while the session runs.
 */
class MeltModel(val candle: CandleType, seed: Long) {
    private val drips: List<Drip> = makeDrips(candle.shape, Random(seed))

    fun stateAt(progressRaw: Float): MeltState {
        val p = progressRaw.coerceIn(0f, 1f)
        val stub = if (candle.shape == CandleShape.JAR) JAR_MIN_LEVEL else STUB
        val height = 1f - (1f - stub) * p

        // A melt pool forms in the first part of the burn, then covers the whole top.
        val poolRamp = smooth(p / POOL_FORM_TIME)
        val poolWidth = when (candle.shape) {
            CandleShape.PILLAR -> 0.35f + 0.55f * poolRamp
            CandleShape.TAPER -> 0.6f + 0.4f * poolRamp
            CandleShape.JAR -> 0.5f + 0.5f * poolRamp
        }
        val rim = when (candle.shape) {
            CandleShape.PILLAR -> 0.035f * poolRamp
            CandleShape.TAPER -> 0.01f * poolRamp
            CandleShape.JAR -> 0f
        }

        // The wick curls and shortens a little as it burns; at the end the flame drowns.
        val wick = 0.055f - 0.012f * p
        val flame = when {
            p >= 1f -> 0f
            p > SPUTTER_START -> 1f - 0.55f * ((p - SPUTTER_START) / (1f - SPUTTER_START))
            else -> 1f
        }

        val visible = ArrayList<VisibleDrip>()
        var puddle = 0f
        for (d in drips) {
            if (p < d.bornAt) continue
            val age = (p - d.bornAt) / DRIP_RUN_TIME
            val grown = smooth(min(1f, age))
            // A drip first swells at the rim, then runs: width and opacity ease in.
            val emerge = smooth((p - d.bornAt) / DRIP_EMERGE_TIME)
            val topAtBirth = 1f - (1f - stub) * d.bornAt
            val bottom = max(0f, topAtBirth - d.maxLength * grown)
            if (bottom <= 0.001f) puddle += d.width * 2.5f
            val top = min(topAtBirth, height + rim)
            val length = top - bottom
            if (length <= 0.0005f) continue
            visible += VisibleDrip(
                x = d.x, top = top, bottom = bottom, width = d.width * (0.35f + 0.65f * emerge),
                freshness = (1f - age / 4f).coerceIn(0f, 1f),
                alpha = emerge * smooth(length / DRIP_FADE_LENGTH),
            )
        }
        // Wax from the shrinking body also collects at the foot of pillars and tapers.
        if (candle.shape != CandleShape.JAR) puddle += 0.25f * p.pow(1.3f)

        return MeltState(
            progress = p,
            height = height,
            poolWidth = poolWidth,
            rim = rim,
            wick = wick,
            flame = flame,
            drips = visible,
            basePuddle = puddle.coerceIn(0f, 1f),
            soot = if (candle.shape == CandleShape.JAR) (0.15f + 0.6f * p).coerceIn(0f, 0.75f) else 0f,
            shoulder = if (candle.shape == CandleShape.JAR) 0f else smooth(p / SHOULDER_TIME),
        )
    }

    /** All drips this candle will ever form (for tests and debugging). */
    fun plannedDrips(): List<Drip> = drips

    companion object {
        /** Wax left when a pillar or taper is finished: a little stub. */
        const val STUB = 0.08f
        /** Wax left at the bottom of a jar. */
        const val JAR_MIN_LEVEL = 0.06f
        const val POOL_FORM_TIME = 0.15f
        const val SPUTTER_START = 0.96f
        const val DRIP_RUN_TIME = 0.07f
        const val DRIP_EMERGE_TIME = 0.02f
        /** Drips shorter than this (fraction of height) fade out instead of vanishing. */
        const val DRIP_FADE_LENGTH = 0.03f
        const val SHOULDER_TIME = 0.3f

        private fun smooth(t: Float): Float {
            val x = t.coerceIn(0f, 1f)
            return x * x * (3f - 2f * x)
        }

        private fun makeDrips(shape: CandleShape, rnd: Random): List<Drip> {
            val count = when (shape) {
                CandleShape.PILLAR -> 7
                CandleShape.TAPER -> 11
                CandleShape.JAR -> 0
            }
            return List(count) { i ->
                // Spread births over the burn so new drips keep appearing.
                val slot = (i + rnd.nextFloat() * 0.8f) / count
                Drip(
                    x = (rnd.nextFloat() * 1.7f - 0.85f),
                    bornAt = 0.06f + slot * 0.82f,
                    maxLength = when (shape) {
                        CandleShape.TAPER -> 0.08f + rnd.nextFloat() * 0.35f
                        else -> 0.05f + rnd.nextFloat() * 0.3f
                    },
                    width = 0.05f + rnd.nextFloat() * 0.06f,
                )
            }.sortedBy { it.bornAt }
        }
    }
}
