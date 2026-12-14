package name.dallastella.kaladroid.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.io.IOException
import name.dallastella.kaladroid.R
import name.dallastella.kaladroid.api.ApiException
import name.dallastella.kaladroid.data.Sync

/** Says why the last refresh failed, how old the tasks are and what to do about it. */
@Composable
fun ErrorBanner(error: IOException, sync: Sync?, onRetry: () -> Unit, onSignOut: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(errorText(LocalResources.current, error))
                if (sync != null) {
                    Text(
                        stringResource(
                            R.string.showing_cached,
                            dateLabels(LocalResources.current, sync).instant(sync.at),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            when (error) {
                is ApiException.Unauthorized -> BannerButton(R.string.change_token, onSignOut)
                is ApiException.LocalNetworkBlocked -> AppSettingsButton(bannerButtonColors())
                else -> BannerButton(R.string.retry, onRetry)
            }
        }
    }
}

@Composable
private fun BannerButton(@StringRes label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, colors = bannerButtonColors()) { Text(stringResource(label)) }
}

@Composable
private fun bannerButtonColors() =
    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer)
