package uz.ttpu.inventar.android.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertTrue

/** NFT-4.4: text/background pairs from the theme must meet WCAG 2.1 AA (4.5:1 for normal text). */
class ThemeContrastTest {

    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun check(name: String, fg: Color, bg: Color, min: Double = 4.5) {
        val r = ratio(fg, bg)
        assertTrue(r >= min, "$name contrast %.2f < $min".format(r))
    }

    @Test
    fun lightSchemeMeetsAA() = with(LightColors) {
        check("onPrimary/primary", onPrimary, primary)
        check("onSurface/surface", onSurface, surface)
        check("onBackground/background", onBackground, background)
        check("onSurfaceVariant/surface", onSurfaceVariant, surface)
        check("onSurfaceVariant/background", onSurfaceVariant, background)
        check("onPrimaryContainer/primaryContainer", onPrimaryContainer, primaryContainer)
        check("primary/surface (links, selected tab)", primary, surface)
        check("error/surface", error, surface)
    }

    @Test
    fun darkSchemeMeetsAA() = with(DarkColors) {
        check("onPrimary/primary", onPrimary, primary)
        check("onSurface/surface", onSurface, surface)
        check("onBackground/background", onBackground, background)
        check("onSurfaceVariant/surface", onSurfaceVariant, surface)
        check("onPrimaryContainer/primaryContainer", onPrimaryContainer, primaryContainer)
        check("error/surface", error, surface)
    }
}
