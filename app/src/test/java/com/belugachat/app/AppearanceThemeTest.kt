package com.belugachat.app

import androidx.compose.ui.graphics.Color
import com.belugachat.app.ui.theme.AccentPalettes
import com.belugachat.app.ui.theme.belugaColorScheme
import com.belugachat.app.ui.theme.belugaTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppearanceThemeTest {
    @Test
    fun typographyScalesAndClampsBounds() {
        val base = belugaTypography(1.0f)
        val large = belugaTypography(1.25f)
        assertEquals(base.bodyLarge.fontSize.value * 1.25f, large.bodyLarge.fontSize.value, 0.01f)
        assertEquals(base.bodyLarge.lineHeight.value * 1.25f, large.bodyLarge.lineHeight.value, 0.01f)

        val tooSmall = belugaTypography(0.4f)
        val minAllowed = belugaTypography(0.85f)
        assertEquals(minAllowed.bodyLarge.fontSize.value, tooSmall.bodyLarge.fontSize.value, 0.001f)

        val tooBig = belugaTypography(3.0f)
        val maxAllowed = belugaTypography(1.50f)
        assertEquals(maxAllowed.bodyLarge.fontSize.value, tooBig.bodyLarge.fontSize.value, 0.001f)
    }

    @Test
    fun colorSchemeAppliesAccentPureBlackAndHighContrast() {
        val arctic = belugaColorScheme(dark = false, accent = "arctic")
        val emerald = belugaColorScheme(dark = false, accent = "emerald")
        assertEquals(AccentPalettes.byId("arctic").lightPrimary, arctic.primary)
        assertEquals(AccentPalettes.byId("emerald").lightPrimary, emerald.primary)
        assertNotEquals(arctic.primary, emerald.primary)

        val pureBlackDark = belugaColorScheme(dark = true, accent = "violet", pureBlack = true)
        assertEquals(Color.Black, pureBlackDark.background)
        assertEquals(Color.Black, pureBlackDark.surface)

        val pureBlackIgnoredInLight = belugaColorScheme(dark = false, accent = "violet", pureBlack = true)
        assertNotEquals(Color.Black, pureBlackIgnoredInLight.background)

        val highContrastLight = belugaColorScheme(dark = false, accent = "arctic", highContrast = true)
        assertEquals(Color.Black, highContrastLight.onSurface)

        val highContrastDark = belugaColorScheme(dark = true, accent = "arctic", highContrast = true)
        assertEquals(Color.White, highContrastDark.onSurface)
    }
}
