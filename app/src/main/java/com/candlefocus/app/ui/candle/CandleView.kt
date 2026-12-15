package com.candlefocus.app.ui.candle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import com.candlefocus.core.candle.CandleType
import com.candlefocus.core.candle.MeltModel
import kotlin.math.abs
import kotlin.math.min

/**
 * A live, melting candle.
 *
 * @param seed different per session so drips land in new places each time.
 * @param progress how much of the candle has burned, 0..1.
 * @param lit whether the flame is burning (false during breaks and when finished).
 * @param gustKey change this value to make the flame waver (for example when the user
 *   comes back to the app).
 * @param animated false draws one still frame (used for small cards in the collection).
 */
@Composable
fun CandleView(
    candle: CandleType,
    seed: Long,
    progress: Float,
    lit: Boolean,
    modifier: Modifier = Modifier,
    gustKey: Int = 0,
    animated: Boolean = true,
) {
    val model = remember(candle.id, seed) { MeltModel(candle, seed) }
    val smoke = remember { Smoke() }
    var time by remember { mutableFloatStateOf(2f) }
    var gust by remember { mutableFloatStateOf(0f) }
    var ember by remember { mutableFloatStateOf(0f) }
    val ignite = remember { Animatable(if (lit) 1f else 0f) }
    var anchor by remember { mutableFloatStateOf(0f) }
    var anchorX by remember { mutableFloatStateOf(0f) }

    // Lighting: the flame grows from the wick. Going out: the wick glows and smokes.
    LaunchedEffect(lit) {
        if (!animated) { ignite.snapTo(if (lit) 1f else 0f); return@LaunchedEffect }
        if (lit) {
            ember = 0f
            ignite.snapTo(0f)
            ignite.animateTo(1f, tween(1200, easing = FastOutSlowInEasing))
        } else {
            if (ignite.value > 0.5f && animated) {
                ember = 1f
                smoke.burst(anchorX, anchor, 6)
            }
            ignite.snapTo(0f)
        }
    }
    LaunchedEffect(gustKey) { if (gustKey != 0) gust = 1f }

    if (animated) {
        LaunchedEffect(Unit) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else min(0.05f, (now - last) / 1e9f)
                    last = now
                    time += dt
                    gust = (gust - dt * 0.8f).coerceAtLeast(0f)
                    if (!lit) {
                        ember = (ember - dt * 0.35f).coerceAtLeast(0f)
                        if (ember > 0.2f && smoke.random.nextFloat() < 0.25f) smoke.burst(anchorX, anchor, 1)
                    }
                    smoke.step(dt)
                }
            }
        }
    }

    Box(modifier) {
        Canvas(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    // Moving a finger near the candle makes the flame waver, like a draft.
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull() ?: continue
                            val dx = abs(c.position.x - c.previousPosition.x)
                            gust = min(1f, gust + min(0.15f, dx / 80f))
                        }
                    }
                },
        ) {
            val ease = 1f - (1f - ignite.value).let { it * it * it }
            val anchorOut = CandlePainter.draw(
                scope = this,
                candle = candle,
                state = model.stateAt(progress),
                wobble = model.plannedDrips().map { it.x }.ifEmpty { listOf(0.3f, -0.5f, 0.7f) },
                time = time,
                lit = lit,
                ignite = if (lit) ease else 0f,
                gust = gust,
                ember = ember,
            )
            anchorX = anchorOut.x
            anchor = anchorOut.y - 2f
            smoke.draw(this)
        }
    }
}

internal data class FlameAnchor(val x: Float, val y: Float)

internal class Smoke {
    val random = kotlin.random.Random(3)
    private class P(var x: Float, var y: Float, val vx: Float, val vy: Float, var life: Float, val max: Float, var r: Float, val ph: Float)

    private val list = ArrayList<P>()

    fun burst(x: Float, y: Float, n: Int) {
        if (x == 0f && y == 0f) return
        repeat(n) {
            list += P(
                x, y, (random.nextFloat() - 0.5f) * 6f, -18f - random.nextFloat() * 14f, 0f,
                2.5f + random.nextFloat() * 1.5f, 2f + random.nextFloat() * 2f, random.nextFloat() * 6f,
            )
        }
    }

    fun step(dt: Float) {
        for (p in list) {
            p.life += dt
            p.x += (p.vx + kotlin.math.sin(p.life * 2.2f + p.ph) * 10f) * dt * DENSITY
            p.y += p.vy * dt * DENSITY
            p.r += dt * 5f * DENSITY
        }
        list.removeAll { it.life > it.max }
    }

    fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope) {
        for (p in list) {
            val a = 0.22f * (1f - p.life / p.max)
            scope.drawCircle(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(androidx.compose.ui.graphics.Color(0xFFBEB9B4).copy(alpha = a), androidx.compose.ui.graphics.Color.Transparent),
                    center = Offset(p.x, p.y), radius = p.r.coerceAtLeast(0.5f),
                ),
                radius = p.r.coerceAtLeast(0.5f), center = Offset(p.x, p.y),
            )
        }
    }

    private companion object {
        /** Smoke speeds are tuned in dp-like units; phones draw in px, so scale up a little. */
        const val DENSITY = 2.5f
    }
}
