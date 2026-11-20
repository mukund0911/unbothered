package app.unbothered.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.unbothered.LogEntry
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** How one log entry looks in a list. */
data class Look(val line: String, val tag: String, val kind: TagKind, val icon: ImageVector)

fun look(e: LogEntry): Look = when {
    e.kind == LogEntry.VOICEMAIL && e.verdict == "FILTERED" ->
        Look(quote(e.text), "Loan offer · hidden", TagKind.Grey, Ic.Voicemail)
    e.kind == LogEntry.VOICEMAIL ->
        Look(quote(e.text), "Delivered to you", TagKind.Sky, Ic.Voicemail)
    e.verdict == "ALLOWED" ->
        Look("Called twice in 5 minutes, so it rang through", "Rang through", TagKind.Green, Ic.Phone)
    e.verdict == "SILENCED" ->
        Look("Unknown number", "Rang silently", TagKind.Grey, Ic.Phone)
    else ->
        Look("Unknown number", "Sent to voicemail", TagKind.Grey, Ic.Phone)
}

private fun quote(text: String) = if (text.isBlank()) "No transcript" else "“${text.trim()}”"

fun timeLabel(t: Long): String =
    if (DateUtils.isToday(t)) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(t))
    else SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(t))

fun dayLabel(t: Long): String = when {
    DateUtils.isToday(t) -> "Today"
    DateUtils.isToday(t + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
    else -> SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(t))
}

@Composable
fun EntryRow(e: LogEntry) {
    val l = look(e)
    val tile = when (l.kind) {
        TagKind.Sky -> C.SkySoft to C.SkyDeep
        TagKind.Green -> C.GreenSoft to C.Green
        TagKind.Grey -> C.GreySoft to C.Faint
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(l.icon, tile.first, tile.second)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.who.ifBlank { "Unknown" }, style = T.rowTitle, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(timeLabel(e.time), style = T.caption)
            }
            Text(
                l.line, style = T.small, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp, bottom = 7.dp),
            )
            Tag(l.tag, l.kind)
        }
    }
}
