package com.twinndroid.ui

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.twinndroid.R
import com.twinndroid.ui.theme.OpeningAnimation
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/** When the opening animation plays, and for how long. Plain Kotlin, so it's unit-tested. */
object IntroRule {
    /** Only a fresh start from the launcher plays it, with the setting on and system animations not removed. */
    fun shouldPlay(setting: OpeningAnimation, recreated: Boolean, animatorScale: Float, launcherStart: Boolean): Boolean =
        !recreated && launcherStart && durationMs(setting, animatorScale) > 0

    /**
     * A tap on the launcher icon: MAIN with the LAUNCHER category. Recents re-sends that same intent
     * with FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY, which doesn't count, even when no state was saved.
     */
    fun isLauncherStart(action: String?, hasLauncherCategory: Boolean, flags: Int): Boolean =
        action == Intent.ACTION_MAIN && hasLauncherCategory && (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0

    /**
     * How long it runs. A system animator scale below 1 shortens it to match; above 1 never stretches it,
     * and 0 (animations removed) gives 0.
     */
    fun durationMs(setting: OpeningAnimation, animatorScale: Float = 1f): Int {
        val base = when (setting) {
            OpeningAnimation.DEFAULT -> 1200
            OpeningAnimation.FAST -> 550
            OpeningAnimation.OFF -> 0
        }
        val scale = if (animatorScale > 0f) min(animatorScale, 1f) else 0f
        return (base * scale).roundToInt()
    }
}

// Where each phase starts and ends, as a share of the whole run. The halves slide in and meet with a
// small click, a ring pulses out and a glow blooms behind them, the clone half lifts as the bar grows,
// the name rises in, everything holds for a beat, then swells a little and fades.
private const val APPEAR_END = 0.22f
private const val MEET_END = 0.36f
private const val CLICK_END = 0.50f
private const val RING_END = 0.64f
private const val GLOW_START = 0.30f
private const val GLOW_END = 0.60f
private const val LIFT_START = 0.40f
private const val LIFT_END = 0.62f
private const val WORD_START = 0.48f
private const val WORD_END = 0.70f
private const val OUT_START = 0.80f
// The droid is drawn in the launcher icon's own 108-unit viewport, centred on (54, 54).
private val DroidUnit = 2.5.dp
private val WordRise = 10.dp

/** Linear progress of the phase running from [start] to [end] of the whole animation. */
private fun span(t: Float, start: Float, end: Float): Float = ((t - start) / (end - start)).coerceIn(0f, 1f)

/** Eased progress of the phase running from [start] to [end] of the whole animation. */
private fun phase(t: Float, start: Float, end: Float): Float = FastOutSlowInEasing.transform(span(t, start, end))

/** Ease-out that runs a little past 1 and settles back, for the clone half's lift. */
private fun backOut(x: Float): Float {
    val c1 = 1.6f
    val c3 = c1 + 1f
    val y = x - 1f
    return 1f + c3 * y * y * y + c1 * y * y
}

/**
 * The opening animation, drawn over the app in the current colour scheme. The two halves of the
 * launcher droid slide in and meet with a small click, a ring pulses out and a soft glow blooms behind
 * them, the clone half lifts away as the bar under them grows from the centre, and the app's name rises
 * in underneath. After a short hold everything swells a little and fades to show the app.
 *
 * It's opaque from its first frame, so nothing else shows between the system splash and the intro.
 * A tap anywhere ends it at once. TalkBack doesn't see it.
 */
@Composable
fun IntroOverlay(durationMs: Int, onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val ended = remember { booleanArrayOf(false) }
    val end = remember { { if (!ended[0]) { ended[0] = true; finish() } } }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(durationMs) {
        if (durationMs > 0) {
            // Own clock: it lasts what it says however the system's animator scale is set.
            val start = withFrameNanos { it }
            while (progress < 1f) {
                val now = withFrameNanos { it }
                progress = ((now - start) / 1_000_000f / durationMs).coerceIn(0f, 1f)
            }
        }
        end()
    }

    val scheme = MaterialTheme.colorScheme
    val background = scheme.background
    val first = scheme.onBackground
    val clone = scheme.primary
    val bar = scheme.primary.copy(alpha = 0.55f)
    val glowColor = scheme.primary
    // The name in two tones, like the droid: the original half's colour, then the clone's.
    val name = stringResource(R.string.app_name)
    val word = remember(name, first, clone) {
        buildAnnotatedString {
            val split = if (name.startsWith("Twinn")) 5 else name.length
            withStyle(SpanStyle(color = first)) { append(name.substring(0, split)) }
            withStyle(SpanStyle(color = clone)) { append(name.substring(split)) }
        }
    }
    val wordStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
    val measurer = rememberTextMeasurer()
    val wordLayout = remember(word, wordStyle, measurer) { measurer.measure(word, wordStyle) }
    // Quarter domes from res/drawable/ic_launcher_foreground.xml.
    val firstDome = remember {
        Path().apply {
            moveTo(30f, 66f)
            arcTo(Rect(30f, 44f, 74f, 88f), 180f, 90f, false)
            lineTo(52f, 66f)
            close()
        }
    }
    val cloneDome = remember {
        Path().apply {
            moveTo(56f, 38f)
            arcTo(Rect(34f, 38f, 78f, 82f), 270f, 90f, false)
            lineTo(56f, 60f)
            close()
        }
    }

    Canvas(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val out = phase(progress, OUT_START, 1f)
                alpha = 1f - out
                scaleX = 1f + 0.06f * out
                scaleY = 1f + 0.06f * out
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    end()
                }
            }
            .clearAndSetSemantics {},
    ) {
        drawRect(background)
        val t = progress
        val appear = phase(t, 0f, APPEAR_END)
        val meet = phase(t, 0f, MEET_END)
        // A quick swell and settle the moment the halves touch.
        val click = 1f + 0.07f * sin(PI.toFloat() * span(t, MEET_END, CLICK_END))
        val ring = span(t, MEET_END, RING_END)
        val glow = phase(t, GLOW_START, GLOW_END)
        val lift = backOut(span(t, LIFT_START, LIFT_END))
        val grow = phase(t, LIFT_START, LIFT_END)
        val wordIn = phase(t, WORD_START, WORD_END)
        val u = DroidUnit.toPx()
        // How far each half still has to travel, in icon units: 40 % of the width at the start.
        val travel = size.width * 0.4f * (1f - meet) / u

        withTransform({
            translate(center.x - 54f * u, center.y - 54f * u)
            scale(u, u, pivot = Offset.Zero)
        }) {
            if (glow > 0f) {
                val radius = 34f + 22f * glow
                drawCircle(
                    Brush.radialGradient(
                        listOf(glowColor.copy(alpha = 0.26f * glow), glowColor.copy(alpha = 0f)),
                        center = Offset(54f, 60f),
                        radius = radius,
                    ),
                    radius = radius,
                    center = Offset(54f, 60f),
                )
            }
            if (ring > 0f && ring < 1f) {
                val eased = FastOutSlowInEasing.transform(ring)
                drawCircle(
                    clone,
                    radius = 20f + 34f * eased,
                    center = Offset(54f, 60f),
                    alpha = 0.45f * (1f - ring),
                    style = Stroke(width = 1.6f - 1f * eased),
                )
            }
            if (grow > 0f) {
                val half = 22.4f * grow
                drawRoundRect(bar, topLeft = Offset(54f - half, 72f), size = Size(half * 2f, 3.2f), cornerRadius = CornerRadius(1.6f))
            }
            scale(click, click, pivot = Offset(54f, 64f)) {
                translate(left = -travel) {
                    drawPath(firstDome, first, alpha = appear)
                    drawLine(first, Offset(41f, 47f), Offset(37f, 39f), strokeWidth = 2.8f, cap = StrokeCap.Round, alpha = appear)
                    drawCircle(background, radius = 2.2f, center = Offset(44f, 57f), alpha = appear)
                }
                // The clone half arrives level with the other one, then lifts (a touch past, then back)
                // to where the icon has it.
                translate(left = travel, top = 6f * (1f - lift)) {
                    drawPath(cloneDome, clone, alpha = appear)
                    drawLine(clone, Offset(67f, 41f), Offset(71f, 33f), strokeWidth = 2.8f, cap = StrokeCap.Round, alpha = appear)
                    drawCircle(background, radius = 2.2f, center = Offset(65f, 51f), alpha = appear)
                }
            }
        }

        if (wordIn > 0f) {
            val top = center.y + 28f * u + WordRise.toPx() * (1f - wordIn)
            drawText(
                wordLayout,
                topLeft = Offset(center.x - wordLayout.size.width / 2f, top),
                alpha = wordIn,
            )
        }
    }
}

/** Off, Fast or Default for the opening animation. Used in Appearance and in the Settings Appearance card. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningAnimationPicker(value: OpeningAnimation, onChange: (OpeningAnimation) -> Unit, modifier: Modifier = Modifier) {
    val choices = listOf(
        OpeningAnimation.OFF to R.string.opening_off,
        OpeningAnimation.FAST to R.string.opening_fast,
        OpeningAnimation.DEFAULT to R.string.opening_default,
    )
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        choices.forEachIndexed { i, (choice, label) ->
            SegmentedButton(
                selected = value == choice,
                onClick = { onChange(choice) },
                shape = SegmentedButtonDefaults.itemShape(i, choices.size),
            ) { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}
