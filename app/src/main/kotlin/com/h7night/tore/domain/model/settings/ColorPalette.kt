/*
 * Copyright (C) 2026 H7Night <h7night@gmail.com>
 * This file is part of Kenko (GPL-3.0-or-later).
 */

package com.h7night.tore.domain.model.settings

import androidx.annotation.StringRes
import com.h7night.tore.R

/**
 * Selectable color style for the app theme.
 *
 * [seedArgb] is the Material Color Utilities seed for the palette; the UI layer
 * generates the full light/dark scheme from it (MaterialKolor). `null` marks
 * [Dynamic] uses Android dynamic color on Android 12+ and a Material fallback below.
 */
enum class ColorPalette(@StringRes val nameRes: Int, val seedArgb: Long? = null) {
    Dynamic(R.string.label_color_style_dynamic),
    TidalSeed(R.string.label_color_style_tidal, 0xFF4285F4),
    Emerald(R.string.label_color_style_emerald, 0xFF0F9D58),
    Amber(R.string.label_color_style_amber, 0xFFF4B400),
    StrawberrySeed(R.string.label_color_style_strawberry, 0xFFE91E63),
    Lavender(R.string.label_color_style_mihon_lavender),
}
