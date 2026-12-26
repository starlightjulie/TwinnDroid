package com.twinndroid.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The Christmas backgrounds: falling candy canes, and strings of lights. Needs nothing from the other
 * styles, so TwinnDroid Lab carries a copy of this file. Pictures are drawn once per [density] and the
 * frames only place them, so nothing big is allocated while it runs.
 */
internal class HolidayScenes(private val density: Float) {
    private val cane by lazy { caneSprite((72 * density).toInt()) }
    private val mint by lazy { mintSprite((36 * density).toInt()) }
    private val bulbs by lazy { BULB_COLORS.map { bulbSprite((22 * density).toInt(), it) } }
    private val glows by lazy { BULB_COLORS.map { glowSprite((48 * density).toInt(), it) } }
    private val wire = Path()

    /** Canes and peppermints tumbling down slowly at three depths, with a little snow behind them. */
    fun candy(ds: DrawScope, w: Float, h: Float, t: Float, tilt: Offset, ink: Color, k: Float, cull: Rect?) = with(ds) {
        snow(this, w, h, t, tilt, ink, k, cull)
        // Far to near, so the big ones pass in front.
        for (i in 0 until CANDIES) {
            val layer = if (i < 10) 0 else if (i < 18) 1 else 2
            val depth = 0.35f + layer * 0.3f
            val isMint = i % 3 == 2
            val size = (when (layer) { 0 -> 24f; 1 -> 40f; else -> 62f } * (if (isMint) 0.55f else 1f) * (0.9f + 0.25f * hash(i, 0f, 9f))) * density
            val travel = t / (when (layer) { 0 -> 46f; 1 -> 34f; else -> 25f } * (0.9f + 0.3f * hash(i, 0f, 1f))) + hash(i, 0f, 2f)
            val life = floor(travel)
            val y = (travel - life) * (h + size * 2) - size + tilt.y * depth * 1.6f
            val sway = sin(t * (0.25f + 0.2f * hash(i, 0f, 3f)) + i) * 14f * density
            val x = hash(i, life, 4f) * w + sway + tilt.x * depth * 1.6f
            if (!visible(cull, x, y, size)) continue
            val spin = (if (i % 2 == 0) 1 else -1) * t * (7f + 9f * hash(i, 0f, 5f)) + hash(i, life, 6f) * 360f
            val alpha = when (layer) { 0 -> 0.30f; 1 -> 0.48f; else -> 0.72f } * k.coerceAtMost(1.1f)
            rotate(spin, Offset(x, y)) { sprite(if (isMint) mint else cane, x, y, size, alpha) }
        }
    }

    /** Strings of coloured lights hanging across the screen, glowing up and down out of step. */
    fun lights(ds: DrawScope, w: Float, h: Float, t: Float, tilt: Offset, ink: Color, k: Float, cull: Rect?) = with(ds) {
        snow(this, w, h, t, tilt, ink, k, cull)
        val rows = (h / (132f * density)).toInt().coerceIn(3, 9)
        for (row in 0 until rows) {
            val near = row % 2 == 0
            val depth = if (near) 1f else 0.5f
            val span = (if (near) 230f else 170f) * density
            val sag = (if (near) 40f else 26f) * density
            val top = (row + 0.12f) / rows * h + tilt.y * depth
            val shift = -span * hash(row, 0f, 1f) + tilt.x * depth
            // The whole string swings a touch, most in the middle of each loop.
            val swing = sin(t * 0.55f + row * 1.9f) * 5f * density
            if (cull != null && (top > cull.bottom + 40 * density || top + sag + 60 * density < cull.top)) continue

            wire.reset()
            wire.moveTo(shift, top)
            val loops = ceil((w - shift) / span).toInt() + 1
            for (n in 0 until loops) {
                val x0 = shift + n * span
                wire.quadraticTo(x0 + span / 2 + swing * 2, top + sag * 2, x0 + span, top)
            }
            drawPath(wire, ink, alpha = (if (near) 0.34f else 0.2f) * k, style = Stroke((if (near) 1.8f else 1.2f) * density, cap = StrokeCap.Round))

            val perLoop = if (near) 7 else 6
            for (n in 0 until loops) for (b in 0 until perLoop) {
                val u = (b + 0.5f) / perLoop
                val bend = 2 * u * (1 - u)
                val x = shift + n * span + u * span + bend * swing * 2
                val y = top + bend * sag * 2
                val size = (if (near) 20f else 13f) * density
                if (!visible(cull, x, y, size * 2.4f)) continue
                val id = n * perLoop + b
                val color = (id + row * 2) % BULB_COLORS.size
                // A slow swell, never a flash: each bulb takes about four to seven seconds to come and go.
                val on = 0.5f + 0.5f * sin(t * (0.9f + 0.6f * hash(id, row.toFloat(), 2f)) + hash(id, row.toFloat(), 3f) * TAU)
                val strength = depth * 0.45f + 0.5f
                val hang = size * 0.42f
                sprite(glows[color], x, y + hang, size * (3f + on), (0.16f + 0.5f * on) * strength * k.coerceAtMost(1f))
                val slope = atan(sag * 2 * (1 - 2 * u) * 2 / span) * 180f / PI.toFloat()
                rotate(slope * 0.45f - swing / density, Offset(x, y)) {
                    sprite(bulbs[color], x, y + hang, size, (0.5f + 0.5f * on) * strength)
                }
            }
        }
    }

    private fun snow(ds: DrawScope, w: Float, h: Float, t: Float, tilt: Offset, ink: Color, k: Float, cull: Rect?) {
        for (i in 0 until 46) {
            val travel = t / (28f + 22f * hash(i, 0f, 11f)) + hash(i, 0f, 12f)
            val life = floor(travel)
            val p = travel - life
            val x = (hash(i, life, 13f) + sin(t * 0.3f + i) * 0.02f) * w + tilt.x * 0.4f
            val y = p * (h + 20f) - 10f + tilt.y * 0.4f
            val r = (0.7f + 1.3f * hash(i, 0f, 14f)) * density
            if (visible(cull, x, y, r)) ds.drawCircle(ink, r, Offset(x, y), alpha = 0.3f * k * sin(p * PI.toFloat()))
        }
    }

    private fun DrawScope.sprite(img: ImageBitmap, x: Float, y: Float, size: Float, alpha: Float) = drawImage(
        img,
        dstOffset = IntOffset((x - size / 2).toInt(), (y - size / 2).toInt()),
        dstSize = IntSize(size.toInt(), size.toInt()),
        alpha = alpha.coerceIn(0f, 1f),
        filterQuality = FilterQuality.Medium,
    )

    private companion object {
        const val CANDIES = 24
        const val TAU = 6.2831855f
        const val RED = 0xFFE1213A.toInt()
        val BULB_COLORS = intArrayOf(0xFFFF4B4B.toInt(), 0xFFFFC93C.toInt(), 0xFF3DDC84.toInt(), 0xFF4FB3FF.toInt(), 0xFFFF7BD0.toInt())

        fun visible(cull: Rect?, x: Float, y: Float, r: Float) =
            cull == null || (x + r >= cull.left && x - r <= cull.right && y + r >= cull.top && y - r <= cull.bottom)

        /** A steady "random" 0..1 for each thing, each time round. */
        fun hash(i: Int, cycle: Float, salt: Float): Float {
            val v = sin(i * 12.9898f + cycle * 78.233f + salt * 37.719f) * 43758.547f
            return v - floor(v)
        }

        fun canvas(size: Int, draw: (Canvas, Paint, Float) -> Unit): ImageBitmap {
            val s = size.coerceAtLeast(8)
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            draw(Canvas(bmp), Paint(Paint.ANTI_ALIAS_FLAG), s.toFloat())
            return bmp.asImageBitmap()
        }

        fun caneSprite(size: Int) = canvas(size) { c, p, s ->
            val tube = s * 0.15f
            val line = AndroidPath().apply {
                moveTo(s * 0.34f, s * 0.42f)
                lineTo(s * 0.34f, s * 0.33f)
                arcTo(s * 0.34f, s * 0.16f, s * 0.68f, s * 0.50f, 180f, 180f, false)
                lineTo(s * 0.68f, s * 0.90f)
            }
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            // A thin dark edge first, so the white still shows on a light page.
            p.color = 0x55701020
            p.strokeWidth = tube * 1.14f
            c.drawPath(line, p)
            p.color = 0xFFFFFFFF.toInt()
            p.strokeWidth = tube
            c.drawPath(line, p)
            stripes(c, p, line, tube)
            // A soft shine down one side.
            p.xfermode = null
            p.style = Paint.Style.STROKE
            p.color = 0x59FFFFFF
            p.strokeWidth = tube * 0.16f
            c.save()
            c.translate(-tube * 0.22f, -tube * 0.1f)
            c.drawPath(line, p)
            c.restore()
        }

        /** Slanted red bands that follow the bend, painted only where the cane already is. */
        private fun stripes(c: Canvas, p: Paint, line: AndroidPath, tube: Float) {
            val measure = PathMeasure(line, false)
            val pos = FloatArray(2)
            val tan = FloatArray(2)
            fun point(at: Float, across: Float): Offset {
                measure.getPosTan(at.coerceIn(0f, measure.length), pos, tan)
                val past = at - at.coerceIn(0f, measure.length)
                return Offset(pos[0] + tan[0] * past - tan[1] * across, pos[1] + tan[1] * past + tan[0] * across)
            }
            p.style = Paint.Style.FILL
            p.color = RED
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            val half = tube * 0.62f
            val band = AndroidPath()
            var at = -tube * 0.3f
            while (at < measure.length + tube) {
                band.reset()
                for (n in 0..12) {
                    val a = -1f + n / 6f
                    val o = point(at + a * tube * 0.32f, a * half)
                    if (n == 0) band.moveTo(o.x, o.y) else band.lineTo(o.x, o.y)
                }
                for (n in 12 downTo 0) {
                    val a = -1f + n / 6f
                    val o = point(at + tube * 0.5f + a * tube * 0.32f, a * half)
                    band.lineTo(o.x, o.y)
                }
                band.close()
                c.drawPath(band, p)
                at += tube
            }
        }

        fun mintSprite(size: Int) = canvas(size) { c, p, s ->
            val m = s / 2
            val r = s * 0.46f
            p.color = 0x55701020
            c.drawCircle(m, m, r * 1.05f, p)
            p.color = 0xFFFFFFFF.toInt()
            c.drawCircle(m, m, r, p)
            p.color = RED
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            val wedge = AndroidPath()
            for (n in 0 until 6) {
                val a = n * TAU / 6
                fun swirl(d: Float, turn: Float) = Offset(m + cos(a + turn + d * 0.9f) * r * 1.1f * d, m + sin(a + turn + d * 0.9f) * r * 1.1f * d)
                wedge.reset()
                wedge.moveTo(m, m)
                for (q in 1..8) swirl(q / 8f, 0f).let { wedge.lineTo(it.x, it.y) }
                for (q in 8 downTo 1) swirl(q / 8f, TAU / 12).let { wedge.lineTo(it.x, it.y) }
                wedge.close()
                c.drawPath(wedge, p)
            }
            p.xfermode = null
            p.color = 0x4DFFFFFF
            c.drawOval(m - r * 0.6f, m - r * 0.75f, m + r * 0.1f, m - r * 0.25f, p)
        }

        fun bulbSprite(size: Int, color: Int) = canvas(size) { c, p, s ->
            p.color = 0xFF17352A.toInt()
            c.drawRoundRect(s * 0.39f, 0f, s * 0.61f, s * 0.26f, s * 0.05f, s * 0.05f, p)
            val glass = AndroidPath().apply {
                moveTo(s * 0.5f, s * 0.98f)
                cubicTo(s * 0.40f, s * 0.86f, s * 0.24f, s * 0.68f, s * 0.24f, s * 0.46f)
                cubicTo(s * 0.24f, s * 0.12f, s * 0.76f, s * 0.12f, s * 0.76f, s * 0.46f)
                cubicTo(s * 0.76f, s * 0.68f, s * 0.60f, s * 0.86f, s * 0.5f, s * 0.98f)
                close()
            }
            p.shader = RadialGradient(
                s * 0.44f, s * 0.42f, s * 0.5f,
                intArrayOf(mix(color, 0xFFFFFFFF.toInt(), 0.65f), color, mix(color, 0xFF000000.toInt(), 0.18f)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
            )
            c.drawPath(glass, p)
        }

        fun glowSprite(size: Int, color: Int) = canvas(size) { c, p, s ->
            val clear = color and 0x00FFFFFF
            p.shader = RadialGradient(
                s / 2, s / 2, s / 2,
                intArrayOf(clear or (0xB0 shl 24), clear or (0x38 shl 24), clear), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
            )
            c.drawCircle(s / 2, s / 2, s / 2, p)
        }

        private fun mix(a: Int, b: Int, f: Float): Int {
            fun ch(shift: Int) = (((a shr shift) and 0xFF) * (1 - f) + ((b shr shift) and 0xFF) * f).toInt() shl shift
            return (0xFF shl 24) or ch(16) or ch(8) or ch(0)
        }
    }
}
