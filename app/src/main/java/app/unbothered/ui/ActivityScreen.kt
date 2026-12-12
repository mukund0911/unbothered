package app.unbothered.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.unbothered.CallRecord
import app.unbothered.History
import app.unbothered.core.Action

private enum class Filter(val label: String) { All("All"), Rang("Rang"), Silent("Silent"), Declined("Declined") }

private fun Filter.test(r: CallRecord) = when (this) {
    Filter.All -> true
    Filter.Rang -> r.action == Action.RING
    Filter.Silent -> r.action == Action.SILENT
    Filter.Declined -> r.action == Action.DECLINE
}

@Composable
fun ActivityScreen(
    padding: PaddingValues,
    calls: List<CallRecord>,
    outcomes: Map<Long, History.Result>,
    onOpen: (CallRecord) -> Unit,
    onClear: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(Filter.All) }
    val shown = calls.filter { filter.test(it) }
    val days = shown.groupBy { dayLabel(it.id) }

    LazyColumn(
        modifier = Modifier.padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = 22.dp, end = 22.dp,
            top = 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Activity", style = T.display, modifier = Modifier.weight(1f))
                if (calls.isNotEmpty()) {
                    Text("Clear", style = T.link, modifier = Modifier.clickable(onClick = onClear).padding(8.dp))
                }
            }
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (f in Filter.entries) Chip(f.label, selected = f == filter, onClick = { filter = f })
            }
        }
        if (shown.isEmpty()) {
            item {
                Text(
                    if (calls.isEmpty()) "Nothing yet. Every call from a number you haven't saved will be listed here. Tap one to see why it was handled that way."
                    else "Nothing in this view.",
                    style = T.small, modifier = Modifier.padding(top = 24.dp, start = 6.dp),
                )
            }
        }
        days.forEach { (day, list) ->
            item(key = day) {
                GroupLabel(day)
                CardBox {
                    list.forEachIndexed { i, r ->
                        if (i > 0) RowDivider()
                        CallRow(r, outcomes[r.id]) { onOpen(r) }
                    }
                }
            }
        }
    }
}
