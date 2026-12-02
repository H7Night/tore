package com.h7night.tore.ui.theme

import androidx.compose.ui.graphics.Color
import com.h7night.tore.domain.model.settings.ColorPalette
import com.h7night.tore.ui.theme.mihon.mihonColorScheme
import kotlin.test.*

class MihonPaletteTest {
    @Test fun `every fixed palette resolves in light and dark modes`() {
        val palettes = ColorPalette.entries.filter { it != ColorPalette.Dynamic && it.seedArgb == null }
        assertEquals(1, palettes.size)
        for (palette in palettes) {
            for (dark in listOf(false, true)) {
                val scheme = assertNotNull(mihonColorScheme(palette, dark), palette.name)
                assertNotEquals(scheme.primary, scheme.onPrimary, palette.name)
                assertNotEquals(scheme.surface, scheme.onSurface, palette.name)
                assertEquals(1f, scheme.surface.alpha, palette.name)
            }
        }
    }
    @Test fun `Lavender resolves both light and dark schemes`() {
        val light = assertNotNull(mihonColorScheme(ColorPalette.Lavender, false))
        val dark = assertNotNull(mihonColorScheme(ColorPalette.Lavender, true))
        assertNotEquals(light.primary, light.surface)
        assertNotEquals(dark.primary, dark.surface)
    }
    @Test fun `existing palettes retain their original resolver`() {
        for (palette in ColorPalette.entries.filter { it == ColorPalette.Dynamic || it.seedArgb != null }) {
            assertNull(mihonColorScheme(palette, false))
            assertNull(mihonColorScheme(palette, true))
        }
    }
}
