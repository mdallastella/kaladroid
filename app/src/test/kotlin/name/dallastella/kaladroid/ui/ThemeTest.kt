package name.dallastella.kaladroid.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    @Test
    fun `text is readable on the background in both themes`() {
        for (colors in listOf(LightColors, DarkColors)) {
            val ratio = contrast(colors.onBackground, colors.background)
            assertTrue("contrast $ratio is below WCAG AA", ratio >= 4.5f)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
