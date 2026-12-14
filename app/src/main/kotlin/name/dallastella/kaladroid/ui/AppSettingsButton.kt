package name.dallastella.kaladroid.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import name.dallastella.kaladroid.R

/** Opens the system's settings for this app, the only place to grant a permission that was refused for good. */
@Composable
fun AppSettingsButton(colors: ButtonColors = ButtonDefaults.textButtonColors()) {
    val context = LocalContext.current
    TextButton(
        onClick = {
            val uri = Uri.fromParts("package", context.packageName, null)
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
        },
        colors = colors,
    ) { Text(stringResource(R.string.app_settings)) }
}
