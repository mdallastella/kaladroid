package name.dallastella.kaladroid.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import name.dallastella.kaladroid.R

/** What keeps reminders from arriving, or arriving on time. */
private enum class ReminderProblem(@param:StringRes val text: Int) {
    NotificationsOff(R.string.notifications_off),
    AlarmsInexact(R.string.alarms_inexact),
}

private fun findProblem(context: Context): ReminderProblem? = when {
    !NotificationManagerCompat.from(context).areNotificationsEnabled() -> ReminderProblem.NotificationsOff
    !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() -> ReminderProblem.AlarmsInexact
    else -> null
}

/** Asks for the permissions that reminders need, one at a time. [onChange] runs when notifications get allowed. */
@Composable
fun ReminderSetupBanner(onChange: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var problem by remember { mutableStateOf(findProblem(context)) }
    var postponed by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { problem = findProblem(context) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        problem = findProblem(context)
        when {
            granted -> onChange()

            // Refused for good: Android doesn't ask again, so only the settings are left.
            activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false ->
                context.openNotificationSettings()
        }
    }
    val current = problem
    if (current == null || postponed) return
    Banner(
        text = stringResource(current.text),
        onAllow = {
            when {
                current == ReminderProblem.AlarmsInexact -> context.openAlarmSettings()

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)

                else -> context.openNotificationSettings()
            }
        },
        onPostpone = { postponed = true },
    )
}

@Composable
private fun Banner(text: String, onAllow: () -> Unit, onPostpone: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
            Text(text)
            Row {
                TextButton(onClick = onAllow) { Text(stringResource(R.string.allow)) }
                TextButton(onClick = onPostpone) { Text(stringResource(R.string.not_now)) }
            }
        }
    }
}

private fun Context.openNotificationSettings() =
    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

private fun Context.openAlarmSettings() = startActivity(
    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", packageName, null)),
)
