package name.dallastella.kaladroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import java.io.IOException
import name.dallastella.kaladroid.R
import name.dallastella.kaladroid.data.QuickPreview
import name.dallastella.kaladroid.data.Sync

private const val MAX_LINES = 4

/** Turns pasted line breaks into spaces. */
private val OneLine = InputTransformation {
    for (i in 0 until length) if (charAt(i) == '\n') replace(i, i + 1, " ")
}

/** Adds a task from a line in kala's quick-add syntax. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(model: QuickAddViewModel, sync: Sync?, onAdded: () -> Unit) {
    val focus = remember { FocusRequester() }
    ModalBottomSheet(
        onDismissRequest = model::hide,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LineField(model.text, isError = model.error != null, onSubmit = { model.add(onAdded) }, focus)
            Suggestions(model)
            Status(model.error, model.preview, dateLabels(LocalResources.current, sync))
            Button(
                onClick = { model.add(onAdded) },
                enabled = model.canAdd,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(if (model.busy) R.string.adding else R.string.add))
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun LineField(state: TextFieldState, isError: Boolean, onSubmit: () -> Unit, focus: FocusRequester) {
    OutlinedTextField(
        state = state,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            // The enter key of a hardware keyboard; on-screen ones have a send key.
            .onPreviewKeyEvent { event ->
                val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                if (enter && event.type == KeyEventType.KeyDown) onSubmit()
                enter
            },
        label = { Text(stringResource(R.string.new_task)) },
        isError = isError,
        inputTransformation = OneLine,
        // One line of syntax, but wrapped so that all of it stays visible.
        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = MAX_LINES),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            // It would change tags: acme into acne.
            autoCorrectEnabled = false,
            imeAction = ImeAction.Send,
        ),
        onKeyboardAction = { onSubmit() },
    )
}

@Composable
private fun Suggestions(model: QuickAddViewModel) {
    val token = currentToken(model.text.text.substring(0, model.text.selection.start)) ?: return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(suggestions(token, model.vocabulary)) { value ->
            SuggestionChip(
                onClick = { model.complete(token, value) },
                label = { Text("${token.prefix}$value") },
            )
        }
    }
}

/** What is wrong with the line, or else what it will add, or else how to write one. */
@Composable
private fun Status(error: IOException?, preview: QuickPreview?, dates: DateLabels) {
    when {
        error != null -> Text(
            errorText(LocalResources.current, error),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
        )

        preview != null -> Preview(preview, dates)

        else -> Text(
            stringResource(R.string.quick_add_help),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun Preview(preview: QuickPreview, dates: DateLabels) {
    Column {
        Text(preview.title, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            preview.dueDate?.let { Detail(stringResource(R.string.due, dates.day(it))) }
            preview.remindAt?.let { Detail(stringResource(R.string.reminder, dates.instant(it))) }
            preview.spent?.let { Detail(stringResource(R.string.spent, dates.period(it))) }
            preview.parent?.let { Detail(stringResource(R.string.subtask_of, taskLabel(it))) }
            if (preview.blocks.isNotEmpty()) {
                Detail(stringResource(R.string.blocks, preview.blocks.joinToString(transform = ::taskLabel)))
            }
            if (preview.blockedBy.isNotEmpty()) {
                Detail(stringResource(R.string.blocked_by, preview.blockedBy.joinToString(transform = ::taskLabel)))
            }
            preview.tags.forEach { Detail(it, color = MaterialTheme.colorScheme.primary) }
        }
    }
}
