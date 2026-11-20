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
import app.unbothered.LogEntry

private enum class Filter(val label: String, val test: (LogEntry) -> Boolean) {
    All("All", { true }),
    Hidden("Hidden", { it.kind == LogEntry.VOICEMAIL && it.verdict == "FILTERED" }),
    Delivered("Delivered", { it.kind == LogEntry.VOICEMAIL && it.verdict == "DELIVERED" }),
    Calls("Calls", { it.kind == LogEntry.CALL }),
}

@Composable
fun ActivityScreen(padding: PaddingValues, entries: List<LogEntry>, onClear: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf(Filter.All) }
    val shown = entries.filter(filter.test)
    val days = shown.groupBy { dayLabel(it.time) }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 22.dp, end = 22.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Activity", style = T.display, modifier = Modifier.weight(1f))
                if (entries.isNotEmpty()) {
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
                    if (entries.isEmpty()) "Nothing yet. Every unknown call and the voicemail it leaves will be listed here."
                    else "Nothing in this view.",
                    style = T.small, modifier = Modifier.padding(top = 24.dp, start = 6.dp),
                )
            }
        }
        days.forEach { (day, list) ->
            item(key = day) {
                GroupLabel(day)
                CardBox {
                    list.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        EntryRow(e)
                    }
                }
            }
        }
    }
}
