package name.dallastella.kaladroid.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/** One of the small facts listed under a task's title. */
@Composable
fun Detail(text: String, weight: FontWeight? = null, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, color = color, fontWeight = weight, style = MaterialTheme.typography.bodySmall)
}
