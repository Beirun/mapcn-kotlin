package io.github.beirun.mapcn

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Colors for controls, popups and tooltips. These match the `--mapcn-*` variables in mapcn,
 * so override a field with `copy` to restyle: `MapcnColors.Light.copy(primary = Color.Red)`.
 */
@Immutable
data class MapcnColors(
    val background: Color,
    val foreground: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    val accent: Color,
    val primary: Color,
    val radius: Dp = 8.dp,
) {
    companion object {
        val Light = MapcnColors(
            background = Color(0xFFFFFFFF),
            foreground = Color(0xFF0A0A0A),
            muted = Color(0xFFF4F4F5),
            mutedForeground = Color(0xFF71717A),
            border = Color(0xFFE4E4E7),
            accent = Color(0xFFF4F4F5),
            primary = Color(0xFF3B82F6),
        )
        val Dark = MapcnColors(
            background = Color(0xFF18181B),
            foreground = Color(0xFFFAFAFA),
            muted = Color(0xFF27272A),
            mutedForeground = Color(0xFFA1A1AA),
            border = Color(0xFF3F3F46),
            accent = Color(0xFF3F3F46),
            primary = Color(0xFF3B82F6),
        )
    }
}

val LocalMapcnColors = staticCompositionLocalOf { MapcnColors.Light }
