// Copied from TwinnDroid's Theme.kt so Lab builds on its own.
package com.twinndroid.lab.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** Light, dark, or follow the system. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

private val LabType = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
)

private fun readableOn(c: Color) = if (c.luminance() > 0.45f) Color(0xFF111111) else Color.White

/** Expands the 7 user-facing colours into a full Material 3 colour scheme. */
fun Palette.toColorScheme(): ColorScheme {
    val p = Color(primary)
    val s = Color(secondary)
    val t = Color(tertiary)
    val rawBg = Color(background)
    val rawSurf = Color(surface)
    val dark = rawBg.luminance() < 0.5f

    // Light mode: the preset backgrounds are near-white, which glares. Dim the page to a soft
    // toned grey and keep cards lighter than it, so they lift off the page.
    val bg = if (dark) rawBg else lerp(rawBg, Color(0xFFE4E2EC), 0.7f)
    val surf = if (dark) rawSurf else lerp(bg, Color.White, 0.68f)
    val onBg = if (dark) Color(0xFFE7E1F3) else Color(0xFF1A1A24)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val primaryContainer = lerp(p, bg, 0.55f)
    val secondaryContainer = lerp(s, bg, 0.6f)
    val tertiaryContainer = lerp(t, bg, 0.6f)
    return base.copy(
        primary = p,
        onPrimary = readableOn(p),
        primaryContainer = primaryContainer,
        onPrimaryContainer = readableOn(primaryContainer),
        secondary = s,
        onSecondary = readableOn(s),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = readableOn(secondaryContainer),
        tertiary = t,
        onTertiary = readableOn(t),
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = readableOn(tertiaryContainer),
        background = bg,
        onBackground = onBg,
        surface = bg,
        onSurface = onBg,
        surfaceVariant = if (dark) lerp(surf, onBg, 0.08f) else lerp(bg, onBg, 0.06f),
        onSurfaceVariant = if (dark) lerp(onBg, bg, 0.25f) else lerp(onBg, bg, 0.3f),
        surfaceContainerLowest = if (dark) lerp(bg, Color.Black, 0.3f) else lerp(bg, Color.Black, 0.05f),
        surfaceContainerLow = if (dark) lerp(bg, surf, 0.5f) else lerp(bg, Color.White, 0.4f),
        surfaceContainer = surf,
        surfaceContainerHigh = if (dark) lerp(surf, onBg, 0.05f) else lerp(surf, Color.White, 0.55f),
        surfaceContainerHighest = if (dark) lerp(surf, onBg, 0.1f) else Color.White,
        surfaceTint = p,
        inverseSurface = onBg,
        inverseOnSurface = bg,
        outline = if (dark) lerp(onBg, bg, 0.45f) else lerp(onBg, bg, 0.55f),
        outlineVariant = if (dark) lerp(onBg, bg, 0.75f) else lerp(onBg, bg, 0.68f),
    )
}

/** Lab's look: the chosen preset in light, dark or system mode, or the wallpaper colours when [dynamic] on Android 12+. */
@Composable
fun LabTheme(presetId: String, mode: ThemeMode, dynamic: Boolean = false, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val scheme = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        val preset = LabPresets.byId(presetId)
        (if (dark) preset.dark else preset.light).toColorScheme()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // The activity draws edge to edge, so the window itself must wear the app's colour, not the
            // system's: otherwise dark mode in Lab with a light phone (or the reverse) shows a mismatched
            // strip behind the bars and behind the warning and storage dialogs.
            window.setBackgroundDrawable(ColorDrawable(scheme.background.toArgb()))
            WindowCompat.getInsetsController(window, view).apply {
                val lightBg = scheme.background.luminance() > 0.5f
                isAppearanceLightStatusBars = lightBg
                isAppearanceLightNavigationBars = lightBg
            }
        }
    }

    MaterialTheme(colorScheme = scheme, typography = LabType, content = content)
}
