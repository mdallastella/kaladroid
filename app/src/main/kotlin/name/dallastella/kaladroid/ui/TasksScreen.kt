package name.dallastella.kaladroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import name.dallastella.kaladroid.R
import name.dallastella.kaladroid.data.Sync
import name.dallastella.kaladroid.data.Task

@Composable
fun TasksScreen(model: TasksViewModel, quickAdd: QuickAddViewModel, modifier: Modifier = Modifier) {
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { model.refresh() }
    val snackbar = remember { SnackbarHostState() }
    quickAdd.added?.let { title ->
        val message = stringResource(R.string.added, title)
        LaunchedEffect(title) {
            snackbar.showSnackbar(message)
            quickAdd.clearAdded()
        }
    }
    TasksContent(
        state = state,
        snackbar = snackbar,
        onRefresh = model::refresh,
        onAdd = quickAdd::show,
        onSignOut = {
            quickAdd.reset()
            model.signOut()
        },
        modifier = modifier,
    )
    if (quickAdd.open) QuickAddSheet(quickAdd, state.sync, onAdded = model::refresh)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TasksContent(
    state: TasksState,
    snackbar: SnackbarHostState,
    onRefresh: () -> Unit,
    onAdd: () -> Unit,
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
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.add_task))
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            state.error?.let { ErrorBanner(it, state.sync, onRefresh, onSignOut) }
            if (state.error == null) ReminderSetupBanner(onChange = onRefresh)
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
    val dates = dateLabels(LocalResources.current, state.sync)
    // A list even when empty, so that it can be pulled to refresh. The padding lets it scroll clear of the button.
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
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
            task.parentTitle?.let { Detail(stringResource(R.string.subtask_of, it)) }
            if (task.blockers.isNotEmpty()) {
                Detail(stringResource(R.string.blocked_by, task.blockers.joinToString()), FontWeight.SemiBold)
            }
            if (task.subtasks > 0) {
                val done = task.subtasks - task.openSubtasks
                Detail(stringResource(R.string.subtasks_done, done, task.subtasks))
            }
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
        blockers = listOf("Get the figures"),
        openSubtasks = 1,
        subtasks = 3,
    )
    KaladroidTheme {
        TasksContent(
            TasksState(listOf(task), Sync(now, "Europe/Rome"), error = IOException()),
            snackbar = SnackbarHostState(),
            onRefresh = {},
            onAdd = {},
            onSignOut = {},
        )
    }
}
