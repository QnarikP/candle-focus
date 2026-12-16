package com.candlefocus.app.ui.candle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.candlefocus.core.candle.CandleShape
import com.candlefocus.core.candle.CandleType
import com.candlefocus.core.candle.MeltState
import com.candlefocus.core.candle.VisibleDrip
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

fun Long.argb(): Color = Color(this.toInt())

/**
 * Draws a realistic candle: shaded wax cylinder, translucent glow near the flame, a melt
 * pool that reflects the flame, drips with glossy beads, a curled wick, a layered flame
 * (blue base, bright core, orange body, halo) and warm light on the table.
 *
 * Same drawing as preview/candle.js, so the browser preview and the app match.
 */
internal object CandlePainter {

    private fun noise(t: Float, s: Float = 0f): Float =
        sin(t + s) * 0.5f + sin(t * 2.31f + s * 1.7f) * 0.3f + sin(t * 5.13f + s * 0.3f) * 0.2f

    fun draw(
        scope: DrawScope,
        candle: CandleType,
        state: MeltState,
        wobble: List<Float>,
        time: Float,
        lit: Boolean,
        ignite: Float,
        gust: Float,
        ember: Float,
    ): FlameAnchor = with(scope) {
        val cw = size.width
        val ch = size.height
        val burning = lit && state.flame > 0f
        val flick = if (burning) {
            (1f + 0.05f * noise(time * 9f, 1f) + 0.03f * noise(time * 23f, 2f) - 0.12f * gust * abs(noise(time * 13f, 4f))) * ignite
        } else 0f

        val wax = candle.wax.argb()
        val shadow = candle.waxShadow.argb()
        val melt = candle.melt.argb()

        val cx = cw / 2f
        val baseY = ch * 0.86f
        val isJar = candle.shape == CandleShape.JAR
        val isTaper = candle.shape == CandleShape.TAPER
        val unitH = ch * 0.42f
        val w = min(cw * 0.3f, ch * 0.26f) * candle.widthScale
        val h = unitH * candle.heightScale
        val bodyW = if (isJar) w * 0.86f else w
        val glassBottom = if (isJar) h * 0.06f else 0f
        val holderH = if (isTaper) ch * 0.035f else 0f
        val footY = baseY - holderH
        val usableH = if (isJar) h * 0.9f - glassBottom else h
        val topY = footY - glassBottom - state.height * usableH
        val rimPx = state.rim * h
        val ry = bodyW * 0.11f

        val wickPx = max(7f, state.wick * unitH * 1.1f)
        val poolY = topY
        val sway = if (burning) noise(time * 1.6f, 3f) * 0.08f + gust * noise(time * 7f, 5f) * 0.35f else 0f
        val flameH = ch * 0.14f * state.flame * flick * (if (isTaper) 0.85f else 1f)
        val fx = cx
        val fy = poolY - wickPx * 0.9f

        // ---------- room ----------
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0D0907), Color(0xFF17100B))))
        val glowI = if (burning) 0.9f * flick * state.flame else 0f
        if (glowI > 0f) {
            drawRect(
                Brush.radialGradient(
                    0f to Color(1f, 0.67f, 0.31f, 0.42f * glowI),
                    0.35f to Color(0.78f, 0.43f, 0.16f, 0.16f * glowI),
                    1f to Color.Transparent,
                    center = Offset(fx, fy - flameH * 0.4f), radius = ch * 0.75f,
                ),
            )
        }
        // Table.
        val tableTop = baseY + 2f - 14f
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF2A1C13), Color(0xFF120C08)), startY = tableTop, endY = ch),
            topLeft = Offset(0f, tableTop), size = Size(cw, ch - tableTop),
        )
        if (glowI > 0f) {
            drawRect(
                Brush.radialGradient(
                    listOf(Color(1f, 0.63f, 0.27f, 0.3f * glowI), Color.Transparent),
                    center = Offset(cx, baseY), radius = cw * 0.55f,
                ),
                topLeft = Offset(0f, tableTop), size = Size(cw, ch - tableTop),
            )
        }
        // Contact shadow.
        drawOval(
            Brush.radialGradient(listOf(Color(0f, 0f, 0f, 0.55f), Color.Transparent), center = Offset(cx, baseY + 2f), radius = w * 0.9f),
            topLeft = Offset(cx - w * 0.9f, baseY + 2f - w * 0.2f), size = Size(w * 1.8f, w * 0.4f),
        )

        if (isTaper) drawHolder(cx, baseY, w, holderH, glowI)

        // Wax puddle at the foot.
        if (!isJar && state.basePuddle > 0.01f) {
            val prx = bodyW * 0.5f * (1.05f + 0.7f * state.basePuddle) * (if (isTaper) 1.4f else 1f)
            val pry = prx * 0.2f
            val py = footY + 1f
            drawPath(
                blob(cx, py, prx, pry, wobble, 0.08f),
                Brush.verticalGradient(listOf(lerp(melt, Color.White, 0.15f), shadow), startY = py - pry, endY = py + pry),
            )
        }

        if (isJar) drawGlassBack(cx, baseY, w, h, candle.glass.argb())

        // ---------- body ----------
        val x0 = cx - bodyW / 2f
        val x1 = cx + bodyW / 2f
        val bodyTop = topY - rimPx
        val footBody = footY - glassBottom
        // As wax melts the sharp top edge softens into a rounded shoulder.
        val shl = bodyW * (if (isTaper) 0.16f else 0.08f) * state.shoulder
        val topRx = bodyW / 2f - shl
        val topRy = ry * (topRx / (bodyW / 2f))
        val body = Path().apply {
            moveTo(x0, bodyTop + shl)
            lineTo(x0, footBody)
            arcTo(Rect(cx - bodyW / 2f, footBody - ry, cx + bodyW / 2f, footBody + ry), 180f, -180f, false)
            lineTo(x1, bodyTop + shl)
            quadTo(this, x1, bodyTop + shl, x1, bodyTop + topRy * 0.6f, x1 - shl, bodyTop)
            arcTo(Rect(cx - topRx, bodyTop - topRy, cx + topRx, bodyTop + topRy), 0f, 180f, false)
            quadTo(this, x0 + shl, bodyTop, x0, bodyTop + topRy * 0.6f, x0, bodyTop + shl)
            close()
        }
        clipPath(body) {
            val fillTop = bodyTop - ry * 2f
            val fillSize = Size(bodyW + 4f, footY - bodyTop + ry * 3f)
            drawRect(
                Brush.horizontalGradient(
                    0f to shadow,
                    0.18f to lerp(wax, shadow, 0.35f),
                    0.4f to lerp(wax, Color.White, 0.12f),
                    0.62f to wax,
                    0.88f to lerp(wax, shadow, 0.6f),
                    1f to lerp(shadow, Color.Black, 0.25f),
                    startX = x0, endX = x1,
                ),
                topLeft = Offset(x0 - 2f, fillTop), size = fillSize,
            )
            if (glowI > 0f) {
                // Light passing through the wax near the flame.
                drawRect(
                    Brush.verticalGradient(
                        0f to Color(1f, 0.75f, 0.43f, 0.55f * glowI),
                        0.5f to Color(1f, 0.59f, 0.27f, 0.18f * glowI),
                        1f to Color.Transparent,
                        startY = bodyTop, endY = bodyTop + min(usableH * 0.45f, bodyW * 1.4f),
                    ),
                    topLeft = Offset(x0 - 2f, fillTop), size = fillSize,
                )
            } else {
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0f, 0f, 0f, 0.25f)), startY = bodyTop, endY = footY),
                    topLeft = Offset(x0 - 2f, fillTop), size = fillSize,
                )
            }
            // Very soft vertical texture so it reads as poured wax.
            for (i in 0 until 9) {
                val xx = x0 + (i + 0.5f) * bodyW / 9f + wobble[i % wobble.size] * 2f
                drawRect(
                    if (i % 2 == 1) Color.White.copy(alpha = 0.022f) else Color.Black.copy(alpha = 0.022f),
                    topLeft = Offset(xx, bodyTop), size = Size(1.2f, footY - bodyTop),
                )
            }
        }

        // ---------- rim and melt pool ----------
        val rimPath = blob(cx, bodyTop, topRx, topRy, wobble, 0.04f * min(1f, state.progress / 0.15f))
        drawPath(
            rimPath,
            Brush.verticalGradient(
                0f to lerp(wax, if (glowI > 0f) Color(0xFFFFD9A0) else Color.White, if (glowI > 0f) 0.45f else 0.12f),
                0.55f to lerp(wax, Color.White, 0.1f),
                1f to lerp(wax, shadow, 0.25f),
                startY = bodyTop - topRy, endY = bodyTop + topRy,
            ),
        )
        if (glowI > 0f) drawPath(rimPath, Color(1f, 0.75f, 0.47f, 0.18f * glowI))

        val prx = topRx * state.poolWidth * 0.94f
        val pry = topRy * state.poolWidth * 0.94f
        val poolCenter = Offset(cx, poolY + rimPx * 0.2f)
        if (state.progress > 0.002f || burning) {
            drawOval(
                Brush.radialGradient(
                    0f to lerp(melt, Color(0xFFFFF3D0), if (burning) 0.45f else 0.1f),
                    0.7f to melt,
                    1f to lerp(melt, shadow, 0.5f),
                    center = poolCenter, radius = max(1f, prx),
                ),
                topLeft = Offset(cx - prx, poolCenter.y - pry), size = Size(prx * 2f, pry * 2f),
            )
            drawArc(
                shadow.copy(alpha = 0.35f), startAngle = 189f, sweepAngle = 162f, useCenter = false,
                topLeft = Offset(cx - prx, poolCenter.y - pry), size = Size(prx * 2f, pry * 2f), style = Stroke(1.5f),
            )
            if (burning) {
                val rc = Offset(fx + sway * flameH * 0.3f, poolY + pry * 0.25f)
                drawOval(
                    Brush.radialGradient(
                        listOf(Color(1f, 0.9f, 0.67f, 0.55f * flick), Color.Transparent),
                        center = rc, radius = max(1f, prx * 0.5f),
                    ),
                    topLeft = Offset(cx - prx * 0.55f, rc.y - pry * 0.5f), size = Size(prx * 1.1f, pry),
                    blendMode = BlendMode.Plus,
                )
            }
        }

        // ---------- drips ----------
        for (d in state.drips) drawDrip(d, cx, footBody, usableH, bodyW, ry, candle, glowI)

        // ---------- wick ----------
        val wickTopX = fx + sway * flameH * 0.08f
        val wick = Path().apply {
            moveTo(cx, poolY + pry * 0.1f)
            quadTo(this, cx, poolY + pry * 0.1f, cx - 1f, poolY - wickPx * 0.6f, wickTopX + (if (burning) 1.5f else 0.5f), fy)
        }
        drawPath(wick, Color(0xFF1D140E), style = Stroke(width = max(3f, cw * 0.006f), cap = StrokeCap.Round))
        val emberGlow = if (burning) 1f else ember
        if (emberGlow > 0f) {
            val ec = Offset(wickTopX + 1.5f, fy)
            drawCircle(
                Brush.radialGradient(listOf(Color(1f, 0.47f, 0.16f, 0.9f * emberGlow), Color.Transparent), center = ec, radius = 8f),
                radius = 8f, center = ec, blendMode = BlendMode.Plus,
            )
        }

        if (burning && flameH > 1f) drawFlame(fx, fy, flameH, sway, candle, flick)

        if (isJar) drawGlassFront(cx, baseY, w, h, candle.glass.argb(), state.soot, glowI, if (burning) fy - flameH else null)

        FlameAnchor(fx, fy)
    }

    /** Quadratic curve as a cubic (works on every Compose version). */
    private fun quadTo(p: Path, x0: Float, y0: Float, qx: Float, qy: Float, x: Float, y: Float) {
        p.cubicTo(x0 + 2f / 3f * (qx - x0), y0 + 2f / 3f * (qy - y0), x + 2f / 3f * (qx - x), y + 2f / 3f * (qy - y), x, y)
    }

    /** A slightly irregular ellipse: melted wax is never a perfect circle. */
    private fun blob(cx: Float, cy: Float, rx: Float, ry: Float, wob: List<Float>, amount: Float): Path = Path().apply {
        val n = 48
        for (i in 0..n) {
            val a = i.toFloat() / n * 2f * PI.toFloat()
            val k = 1f + amount * (wob[i % wob.size] * 0.5f + sin(a * 3f + wob[0] * 3f) * 0.5f)
            val x = cx + cos(a) * rx * k
            val y = cy + sin(a) * ry * k
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun DrawScope.drawDrip(
        d: VisibleDrip, cx: Float, footY: Float, usableH: Float, bodyW: Float, ry: Float, candle: CandleType, glowI: Float,
    ) {
        val nx = d.x * 0.92f
        val curve = sqrt(max(0f, 1f - nx * nx))
        val x = cx + nx * bodyW / 2f
        val edge = ry * curve
        val yTop = footY - d.top * usableH + edge
        val yBot = footY - d.bottom * usableH + edge * 0.6f
        if (yBot <= yTop + 0.5f) return
        val a = d.alpha.coerceIn(0f, 1f)
        val w = max(5f, d.width * bodyW * (0.6f + 0.4f * curve) * (if (candle.shape == CandleShape.TAPER) 1.5f else 1.15f))
        // The bead at the tip grows with the drip instead of appearing at full size.
        val bulb = w * 0.6f * min(1f, (yBot - yTop) / (w * 1.6f))
        val shadow = candle.waxShadow.argb()
        val base = lerp(candle.melt.argb(), candle.wax.argb(), 1f - d.freshness * 0.6f)
        val path = Path().apply {
            moveTo(x - w * 0.7f, yTop - 1f)
            quadTo(this, x - w * 0.7f, yTop - 1f, x - w * 0.55f, yTop + w * 0.4f, x - w * 0.48f, yTop + w)
            lineTo(x - w * 0.46f, yBot - bulb * 1.2f)
            arcTo(Rect(x - bulb, yBot - bulb * 2f, x + bulb, yBot), 180f, -180f, false)
            lineTo(x + w * 0.48f, yTop + w)
            quadTo(this, x + w * 0.48f, yTop + w, x + w * 0.55f, yTop + w * 0.4f, x + w * 0.7f, yTop - 1f)
            close()
        }
        drawPath(
            path,
            Brush.horizontalGradient(
                0f to lerp(base, shadow, 0.55f),
                0.35f to lerp(base, Color.White, 0.12f + 0.12f * d.freshness),
                0.7f to base,
                1f to lerp(base, shadow, 0.7f),
                startX = x - w / 2f, endX = x + w / 2f,
            ),
            alpha = a,
        )
        drawLine(
            Color.White.copy(alpha = (0.18f + 0.25f * d.freshness) * a),
            Offset(x - w * 0.12f, yTop + w * 0.8f), Offset(x - w * 0.12f, yBot - bulb * 1.1f),
            strokeWidth = max(1.5f, w * 0.14f), cap = StrokeCap.Round,
        )
        if (glowI > 0f) {
            drawCircle(Color(0xFFFFB36A).copy(alpha = 0.25f * glowI * a), radius = bulb * 0.35f, center = Offset(x - bulb * 0.25f, yBot - bulb * 0.6f))
        }
    }

    private fun flamePath(fx: Float, fy: Float, h: Float, w: Float, sway: Float): Path = Path().apply {
        val tipX = fx + sway * h
        val tipY = fy - h
        moveTo(tipX, tipY)
        cubicTo(fx + w * 0.25f + sway * h * 0.5f, fy - h * 0.62f, fx + w * 0.62f, fy - h * 0.22f, fx + w * 0.42f, fy - h * 0.02f)
        cubicTo(fx + w * 0.28f, fy + w * 0.36f, fx - w * 0.28f, fy + w * 0.36f, fx - w * 0.42f, fy - h * 0.02f)
        cubicTo(fx - w * 0.62f, fy - h * 0.22f, fx - w * 0.25f + sway * h * 0.5f, fy - h * 0.62f, tipX, tipY)
        close()
    }

    private fun DrawScope.drawFlame(fx: Float, fy: Float, h: Float, sway: Float, candle: CandleType, flick: Float) {
        val w = h * 0.36f
        val outer = candle.flameOuter.argb()
        val core = candle.flameCore.argb()
        // Halo.
        drawRect(
            Brush.radialGradient(
                0f to outer.copy(alpha = 0.32f * flick),
                0.4f to outer.copy(alpha = 0.08f * flick),
                1f to Color.Transparent,
                center = Offset(fx, fy - h * 0.45f), radius = h * 1.7f,
            ),
            topLeft = Offset(fx - h * 2f, fy - h * 2.4f), size = Size(h * 4f, h * 3.6f), blendMode = BlendMode.Plus,
        )
        // Soft glow around the flame body (stands in for a blur).
        withTransform({ scale(1.25f, 1.12f, Offset(fx, fy)) }) {
            drawPath(
                flamePath(fx, fy, h, w, sway),
                Brush.verticalGradient(
                    listOf(Color.Transparent, outer.copy(alpha = 0.25f), outer.copy(alpha = 0.12f), Color.Transparent),
                    startY = fy + w * 0.3f, endY = fy - h,
                ),
                blendMode = BlendMode.Plus,
            )
        }
        // Outer flame.
        drawPath(
            flamePath(fx, fy, h, w, sway),
            Brush.verticalGradient(
                0f to Color(0.27f, 0.43f, 1f, 0.55f),
                0.1f to outer.copy(alpha = 0.55f),
                0.35f to lerp(outer, core, 0.5f).copy(alpha = 0.85f),
                0.75f to outer.copy(alpha = 0.6f),
                1f to outer.copy(alpha = 0f),
                startY = fy + w * 0.3f, endY = fy - h,
            ),
            blendMode = BlendMode.Plus,
        )
        // Bright core.
        val coreH = h * 0.66f
        val coreY = fy - h * 0.06f
        drawPath(
            flamePath(fx, coreY, coreH, w * 0.58f, sway * 0.8f),
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.18f to core.copy(alpha = 0.9f),
                0.6f to core.copy(alpha = 0.75f),
                1f to core.copy(alpha = 0f),
                startY = coreY, endY = coreY - coreH,
            ),
            blendMode = BlendMode.Plus,
        )
        // Blue base around the wick.
        val bc = Offset(fx, fy - w * 0.05f)
        drawOval(
            Brush.radialGradient(
                0f to Color(0.24f, 0.35f, 1f, 0f),
                0.55f to Color(0.31f, 0.47f, 1f, 0.35f),
                1f to Color.Transparent,
                center = bc, radius = w * 0.55f,
            ),
            topLeft = Offset(fx - w * 0.5f, bc.y - w * 0.42f), size = Size(w, w * 0.84f), blendMode = BlendMode.Plus,
        )
        // Dark vapour zone right at the wick.
        val dz = Offset(fx + 1f, fy - w * 0.15f)
        drawCircle(
            Brush.radialGradient(listOf(Color(0.24f, 0.12f, 0.04f, 0.35f), Color.Transparent), center = dz, radius = w * 0.22f),
            radius = w * 0.22f, center = dz,
        )
    }

    private fun DrawScope.drawHolder(cx: Float, baseY: Float, w: Float, holderH: Float, glowI: Float) {
        val dishR = w * 1.25f
        val brass = Brush.horizontalGradient(
            0f to Color(0xFF5A4220), 0.35f to Color(0xFFD9B56E), 0.55f to Color(0xFFA8823F), 1f to Color(0xFF4A3518),
            startX = cx - dishR, endX = cx + dishR,
        )
        drawOval(brass, topLeft = Offset(cx - dishR, baseY - dishR * 0.2f), size = Size(dishR * 2f, dishR * 0.4f))
        drawArc(
            Color(1f, 0.9f, 0.67f, 0.25f), 180f, 180f, true,
            topLeft = Offset(cx - dishR * 0.9f, baseY - 2f - dishR * 0.16f), size = Size(dishR * 1.8f, dishR * 0.32f),
        )
        val cupW = w * 0.75f
        val cup = Path().apply {
            moveTo(cx - cupW, baseY - 2f)
            lineTo(cx - cupW * 0.85f, baseY - holderH)
            arcTo(Rect(cx - cupW * 0.85f, baseY - holderH - cupW * 0.17f, cx + cupW * 0.85f, baseY - holderH + cupW * 0.17f), 180f, 180f, false)
            lineTo(cx + cupW, baseY - 2f)
            arcTo(Rect(cx - cupW, baseY - 2f - cupW * 0.2f, cx + cupW, baseY - 2f + cupW * 0.2f), 0f, 180f, false)
            close()
        }
        drawPath(cup, brass)
        if (glowI > 0f) {
            drawOval(
                Color(1f, 0.75f, 0.39f, 0.2f * glowI),
                topLeft = Offset(cx - cupW * 0.45f, baseY - holderH * 0.95f), size = Size(cupW * 0.4f, holderH * 0.7f),
            )
        }
    }

    private fun DrawScope.drawGlassBack(cx: Float, baseY: Float, w: Float, h: Float, glass: Color) {
        val gry = w * 0.11f
        val top = baseY - h * 0.9f
        drawRect(Color.White.copy(alpha = 0.04f), topLeft = Offset(cx - w / 2f, top), size = Size(w, baseY - top))
        drawOval(glass, topLeft = Offset(cx - w / 2f * 0.97f, baseY - h * 0.03f - gry), size = Size(w * 0.97f, gry * 2f))
    }

    private fun DrawScope.drawGlassFront(cx: Float, baseY: Float, w: Float, h: Float, glass: Color, soot: Float, glowI: Float, flameTop: Float?) {
        val top = baseY - h * 0.9f
        val gry = w * 0.11f
        val x0 = cx - w / 2f
        val x1 = cx + w / 2f
        val jar = Path().apply {
            moveTo(x0, top)
            lineTo(x0, baseY)
            arcTo(Rect(x0, baseY - gry, x1, baseY + gry), 180f, -180f, false)
            lineTo(x1, top)
            arcTo(Rect(x0, top - gry, x1, top + gry), 0f, 180f, false)
            close()
        }
        clipPath(jar) {
            val area = Size(w, h + gry * 2f)
            val origin = Offset(x0, top - gry)
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.White.copy(alpha = 0.22f), 0.08f to glass, 0.5f to Color.White.copy(alpha = 0.03f),
                    0.92f to glass, 1f to Color.White.copy(alpha = 0.18f), startX = x0, endX = x1,
                ),
                topLeft = origin, size = area,
            )
            if (soot > 0f) {
                drawRect(
                    Brush.verticalGradient(listOf(Color(0.08f, 0.05f, 0.04f, 0.55f * soot), Color.Transparent), startY = top, endY = top + h * 0.35f),
                    topLeft = origin, size = Size(w, h * 0.4f),
                )
            }
            if (glowI > 0f) {
                val c = Offset(cx, flameTop ?: top)
                drawRect(
                    Brush.radialGradient(listOf(Color(1f, 0.75f, 0.43f, 0.28f * glowI), Color.Transparent), center = c, radius = w * 0.8f),
                    topLeft = origin, size = area,
                )
            }
            drawRect(Color.White.copy(alpha = 0.22f), topLeft = Offset(x0 + w * 0.12f, top + 6f), size = Size(w * 0.05f, h * 0.8f))
            drawRect(Color.White.copy(alpha = 0.10f), topLeft = Offset(x0 + w * 0.2f, top + 10f), size = Size(w * 0.02f, h * 0.7f))
        }
        drawOval(Color.White.copy(alpha = 0.35f), topLeft = Offset(x0, top - gry), size = Size(w, gry * 2f), style = Stroke(3f))
        drawArc(
            Color.White.copy(alpha = 0.15f), 0f, 180f, false,
            topLeft = Offset(x0, baseY - gry), size = Size(w, gry * 2f), style = Stroke(3f),
        )
    }
}
