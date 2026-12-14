package name.dallastella.kaladroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import name.dallastella.kaladroid.R
import name.dallastella.kaladroid.data.Sync
import name.dallastella.kaladroid.data.Task

@Composable
fun TasksScreen(model: TasksViewModel, modifier: Modifier = Modifier) {
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { model.refresh() }
    TasksContent(state, onRefresh = model::refresh, onSignOut = model::signOut, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TasksContent(
    state: TasksState,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.open_tasks)) },
                actions = {
                    TextButton(onClick = { confirmSignOut = true }) { Text(stringResource(R.string.sign_out)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            state.error?.let { ErrorBanner(it, state.sync, onRefresh, onSignOut) }
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                TaskList(state)
            }
        }
    }
    if (confirmSignOut) {
        SignOutDialog(
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            },
            onDismiss = { confirmSignOut = false },
        )
    }
}

@Composable
private fun TaskList(state: TasksState) {
    val dates = dateLabels(state.sync)
    // A list even when empty, so that it can be pulled to refresh.
    LazyColumn(Modifier.fillMaxSize()) {
        if (state.tasks.isEmpty() && state.sync != null) {
            item {
                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.no_tasks))
                }
            }
        }
        items(state.tasks, key = { it.id }) { task ->
            TaskRow(task, dates)
            HorizontalDivider()
        }
    }
}

@Composable
internal fun dateLabels(sync: Sync?) = DateLabels(
    now = Instant.now(),
    profile = zoneOf(sync),
    names = DayNames(
        yesterday = stringResource(R.string.yesterday),
        today = stringResource(R.string.today),
        tomorrow = stringResource(R.string.tomorrow),
    ),
    locale = LocalConfiguration.current.locales[0],
)

/** The profile's timezone, or the device's if it isn't known here. */
private fun zoneOf(sync: Sync?): ZoneId = try {
    sync?.let { ZoneId.of(it.timezone) }
} catch (_: DateTimeException) {
    null
} ?: ZoneId.systemDefault()

@Composable
private fun TaskRow(task: Task, dates: DateLabels) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(task.title, style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // A derived priority only repeats what the due date says.
            if (task.priority != null && !task.priorityDerived) {
                Detail(stringResource(R.string.priority, task.priority), FontWeight.SemiBold)
            }
            task.dueDate?.let { due ->
                val label = stringResource(R.string.due, dates.day(due))
                if (dates.isPast(due)) Detail(label, FontWeight.SemiBold, colors.error) else Detail(label)
            }
            if (task.remindAt != null && task.remindedAt == null) {
                Detail(stringResource(R.string.reminder, dates.instant(task.remindAt)))
            }
            tagLabels(task.tags).forEach { Detail(it, color = colors.primary) }
        }
    }
}

@Composable
private fun Detail(
    text: String,
    weight: FontWeight? = null,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(text, color = color, fontWeight = weight, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SignOutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sign_out_title)) },
        text = { Text(stringResource(R.string.sign_out_text)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.sign_out)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Preview
@Composable
private fun TasksPreview() {
    val now = Instant.now()
    val task = Task(
        id = 1,
        position = 0,
        title = "Write the report",
        tags = listOf("client:acme", "priority:high", "project:kala:api", "status:open"),
        priority = "high",
        priorityDerived = false,
        dueDate = LocalDate.now().minusDays(1),
        remindAt = now.plus(1, ChronoUnit.HOURS),
        remindedAt = null,
    )
    KaladroidTheme {
        TasksContent(
            TasksState(listOf(task), Sync(now, "Europe/Rome"), error = IOException()),
            onRefresh = {},
            onSignOut = {},
        )
    }
}
