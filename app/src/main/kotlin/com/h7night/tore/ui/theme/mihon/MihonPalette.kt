package com.h7night.tore.ui.theme.mihon

import androidx.compose.material3.ColorScheme
import com.h7night.tore.domain.model.settings.ColorPalette

internal interface MihonPalette { val lightScheme: ColorScheme; val darkScheme: ColorScheme }

internal fun mihonColorScheme(palette: ColorPalette, isDark: Boolean): ColorScheme? {
    if (palette != ColorPalette.Lavender) return null
    return if (isDark) LavenderColorScheme.darkScheme else LavenderColorScheme.lightScheme
}
