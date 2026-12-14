package name.dallastella.kaladroid.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The primary and background colours of kala's web/src/theme.ts.
internal val LightColors = lightColorScheme(
    primary = Color(0xFF5B5BD6),
    background = Color(0xFFF7F7F9),
    surface = Color(0xFFF7F7F9),
)
internal val DarkColors = darkColorScheme(
    primary = Color(0xFF9B9BF4),
    background = Color(0xFF111114),
    surface = Color(0xFF111114),
)

@Composable
fun KaladroidTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
