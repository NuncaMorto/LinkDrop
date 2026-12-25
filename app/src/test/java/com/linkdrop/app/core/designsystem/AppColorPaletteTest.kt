package com.linkdrop.app.core.designsystem

import com.linkdrop.app.domain.model.AppColorPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppColorPaletteTest {

    @Test
    fun `provides system dynamic palette plus exactly 8 curated Material 3 palettes`() {
        val all = AppColorPalette.entries
        assertEquals(9, all.size)
        assertEquals(1, all.count { it.isDynamic })
        assertEquals(8, all.count { !it.isDynamic })
        assertEquals(AppColorPalette.SYSTEM, all.first())
    }

    @Test
    fun `all 8 static palettes have distinct light and dark primary colors`() {
        val staticPalettes = AppColorPalette.entries.filterNot { it.isDynamic }
        val lightPrimaries = staticPalettes.map { it.staticColorScheme(darkTheme = false).primary }.toSet()
        val darkPrimaries = staticPalettes.map { it.staticColorScheme(darkTheme = true).primary }.toSet()

        assertEquals(8, lightPrimaries.size)
        assertEquals(8, darkPrimaries.size)

        staticPalettes.forEach { palette ->
            val light = palette.staticColorScheme(darkTheme = false)
            val dark = palette.staticColorScheme(darkTheme = true)
            assertNotEquals("Light and dark background should differ for $palette", light.background, dark.background)
            assertNotEquals("Primary and onPrimary should differ for $palette (light)", light.primary, light.onPrimary)
            assertNotEquals("Primary and onPrimary should differ for $palette (dark)", dark.primary, dark.onPrimary)

            val preview = palette.previewColors(darkTheme = false)
            assertEquals(light.primary, preview.primary)
            assertEquals(light.secondary, preview.secondary)
            assertEquals(light.tertiary, preview.tertiary)
        }
    }

    @Test
    fun `all palettes have non-blank display labels and subtitles`() {
        AppColorPalette.entries.forEach { palette ->
            assertTrue(palette.displayName.isNotBlank())
            assertTrue(palette.subtitle.isNotBlank())
        }
    }
}
