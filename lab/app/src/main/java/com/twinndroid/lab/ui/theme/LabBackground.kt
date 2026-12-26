package com.twinndroid.lab.ui.theme

import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

/** Lab's moving backgrounds. */
enum class LabBackdrop {
    NONE, CANDY, LIGHTS;

    companion object {
        /** A holiday preset brings its background and takes it along when you leave. One you picked yourself stays. */
        fun afterPreset(current: LabBackdrop, from: LabPreset, to: LabPreset): LabBackdrop =
            to.backdrop ?: if (current == from.backdrop) NONE else current
    }
}

/** True while a moving background is showing, so screens and cards let some of it through. */
val LocalBackdropOn = staticCompositionLocalOf { false }

/** Puts [style] behind [content]. The content keeps its place in the tree either way, so switching never resets a screen. */
@Composable
fun LabBackground(style: LabBackdrop, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        if (style != LabBackdrop.NONE) Scene(style)
        CompositionLocalProvider(LocalBackdropOn provides (style != LabBackdrop.NONE), content = content)
    }
}

/** Draws [style]. It holds still when animations are off in Android's settings, and stops while Lab isn't in front. */
@Composable
private fun Scene(style: LabBackdrop) {
    val density = LocalDensity.current.density
    val scenes = remember(density) { HolidayScenes(density) }
    val time = remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val lifecycle = LocalLifecycleOwner.current
    if (!still) {
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var last = 0L
                while (true) withFrameNanos { now ->
                    if (last != 0L) time.floatValue += ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    last = now
                }
            }
        }
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ink = if (dark) Color.White else Color(0xFF1A1A2A)
    val k = if (dark) 1f else 1.15f
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val t = time.floatValue
            if (style == LabBackdrop.CANDY) scenes.candy(this, size.width, size.height, t, Offset.Zero, ink, k, null)
            else scenes.lights(this, size.width, size.height, t, Offset.Zero, ink, k, null)
        },
    )
}
