// Copied from TwinnDroid's ThemeConfig.kt so Lab builds on its own.
package com.twinndroid.lab.ui.theme

/** The user-facing colours of a look. Values are ARGB. */
data class Palette(
    val primary: Long,
    val secondary: Long,
    val tertiary: Long,
    val background: Long,
    val surface: Long,
    val headerStart: Long,
    val headerEnd: Long,
)

/** A named pair of palettes, one for dark mode and one for light mode. [backdrop], if set, comes along with them. */
class LabPreset(val id: String, val name: String, val dark: Palette, val light: Palette, val backdrop: LabBackdrop? = null)

object LabPresets {
    val all = listOf(
        LabPreset(
            "default", "TwinnDroid",
            dark = Palette(0xFFB9A3FF, 0xFF2EE6B6, 0xFFFFB0CB, 0xFF0F0D1A, 0xFF1C1830, 0xFF1E1450, 0xFF7C4DFF),
            light = Palette(0xFF5B30E0, 0xFF006B54, 0xFFB4245E, 0xFFFCF8FF, 0xFFF0EBF8, 0xFF1E1450, 0xFF7C4DFF),
        ),
        LabPreset(
            "candycane", "Candy cane",
            dark = Palette(0xFFFF8E98, 0xFF8FE3B4, 0xFFFFDDE0, 0xFF17090C, 0xFF281317, 0xFF7D0C1E, 0xFFD91F37),
            light = Palette(0xFFC2182F, 0xFF1C7A49, 0xFF9C3A57, 0xFFFFF7F7, 0xFFFBE6E7, 0xFF7D0C1E, 0xFFD91F37),
            backdrop = LabBackdrop.CANDY,
        ),
        LabPreset(
            "xmaslights", "Xmas lights",
            dark = Palette(0xFF7FD69A, 0xFFFF948F, 0xFFFFD166, 0xFF070D1C, 0xFF121B33, 0xFF0B3D27, 0xFF1F8F4A),
            light = Palette(0xFF1B7A43, 0xFFB3202E, 0xFF8A6400, 0xFFF7FBF8, 0xFFE5F0E8, 0xFF0B3D27, 0xFF1F8F4A),
            backdrop = LabBackdrop.LIGHTS,
        ),
        LabPreset(
            "midnight", "Midnight AMOLED",
            dark = Palette(0xFF82B1FF, 0xFF64FFDA, 0xFFFF8A80, 0xFF000000, 0xFF121212, 0xFF0D1B3D, 0xFF2962FF),
            light = Palette(0xFF2962FF, 0xFF00897B, 0xFFD32F2F, 0xFFF7F9FF, 0xFFE8EEFB, 0xFF0D1B3D, 0xFF2962FF),
        ),
        LabPreset(
            "ocean", "Ocean",
            dark = Palette(0xFF4FC3F7, 0xFF80CBC4, 0xFFFFCC80, 0xFF06131C, 0xFF10242F, 0xFF01579B, 0xFF00ACC1),
            light = Palette(0xFF0277BD, 0xFF00796B, 0xFFEF6C00, 0xFFF3FAFE, 0xFFE1F1F8, 0xFF01579B, 0xFF00ACC1),
        ),
        LabPreset(
            "mint", "Mint",
            dark = Palette(0xFF81C784, 0xFFDCE775, 0xFFFFB74D, 0xFF0B140C, 0xFF172419, 0xFF1B5E20, 0xFF689F38),
            light = Palette(0xFF2E7D32, 0xFF827717, 0xFFE65100, 0xFFF5FAF3, 0xFFE4EFE1, 0xFF1B5E20, 0xFF689F38),
        ),
        LabPreset(
            "sunset", "Sunset",
            dark = Palette(0xFFFF9E80, 0xFFFFD180, 0xFFF48FB1, 0xFF1A0E0E, 0xFF2A1818, 0xFFB71C1C, 0xFFFF6F00),
            light = Palette(0xFFD84315, 0xFFB26A00, 0xFFC2185B, 0xFFFFF8F4, 0xFFFBE9E0, 0xFFB71C1C, 0xFFFF6F00),
        ),
        LabPreset(
            "rose", "Rose",
            dark = Palette(0xFFF8BBD0, 0xFFCE93D8, 0xFFFFE082, 0xFF180C12, 0xFF28161F, 0xFF880E4F, 0xFFEC407A),
            light = Palette(0xFFC2185B, 0xFF7B1FA2, 0xFFB28704, 0xFFFFF7FA, 0xFFFBE4EC, 0xFF880E4F, 0xFFEC407A),
        ),
        LabPreset(
            "mono", "High contrast",
            dark = Palette(0xFFFFFFFF, 0xFFBDBDBD, 0xFFFFEB3B, 0xFF000000, 0xFF1A1A1A, 0xFF000000, 0xFF424242),
            light = Palette(0xFF000000, 0xFF424242, 0xFF8D6E00, 0xFFFFFFFF, 0xFFEEEEEE, 0xFF212121, 0xFF616161),
        ),
        LabPreset(
            "lavender", "Lavender",
            dark = Palette(0xFFC5C0FF, 0xFF8FD3FF, 0xFFFFB4E1, 0xFF0A0A10, 0xFF16161F, 0xFF1C1A33, 0xFF4B45A8),
            light = Palette(0xFF5B54C9, 0xFF0A6E8A, 0xFFA23A75, 0xFFFBFAFF, 0xFFEEEDFA, 0xFF1C1A33, 0xFF4B45A8),
        ),
        LabPreset(
            "cyberpunk", "Cyberpunk",
            dark = Palette(0xFFFF2BD6, 0xFF00F0FF, 0xFFF9F002, 0xFF07010F, 0xFF160A26, 0xFF3A0CA3, 0xFFFF2BD6),
            light = Palette(0xFFC2009E, 0xFF007C8A, 0xFF8A8200, 0xFFFFF5FD, 0xFFF6E6F7, 0xFF3A0CA3, 0xFFFF2BD6),
        ),
        LabPreset(
            "nord", "Nord",
            dark = Palette(0xFF88C0D0, 0xFFA3BE8C, 0xFFEBCB8B, 0xFF2E3440, 0xFF3B4252, 0xFF3B4252, 0xFF5E81AC),
            light = Palette(0xFF5E81AC, 0xFF4F7A3A, 0xFFA87B12, 0xFFECEFF4, 0xFFE5E9F0, 0xFF3B4252, 0xFF5E81AC),
        ),
        LabPreset(
            "dracula", "Dracula",
            dark = Palette(0xFFBD93F9, 0xFF50FA7B, 0xFFFF79C6, 0xFF1E1F29, 0xFF282A36, 0xFF282A36, 0xFF6272A4),
            light = Palette(0xFF7C4DD6, 0xFF1E8F45, 0xFFC2367F, 0xFFF8F8F2, 0xFFECECF4, 0xFF282A36, 0xFF6272A4),
        ),
        LabPreset(
            "matcha", "Matcha",
            dark = Palette(0xFFA8C686, 0xFFE8D8A8, 0xFFF2A07B, 0xFF10140C, 0xFF1C2316, 0xFF2F4A22, 0xFF7A9A55),
            light = Palette(0xFF4E6E31, 0xFF7A6A2E, 0xFFB5532A, 0xFFFBFCF5, 0xFFEDF1E3, 0xFF2F4A22, 0xFF7A9A55),
        ),
    )

    /** The preset with this id, or the default one if there is none. */
    fun byId(id: String): LabPreset = all.firstOrNull { it.id == id } ?: all.first()
}
