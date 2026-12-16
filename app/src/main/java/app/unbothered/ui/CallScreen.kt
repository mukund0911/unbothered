package app.unbothered.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.unbothered.CallRecord
import app.unbothered.History
import app.unbothered.core.Phone
import java.text.DateFormat
import java.util.Date

/** One screened call: what happened, why, and everything the phone knew (diagnostics). */
@Composable
fun CallScreen(
    r: CallRecord,
    outcome: History.Result?,
    trusted: Boolean,
    blocked: Boolean,
    onTrust: () -> Unit,
    onBlock: () -> Unit,
    onForget: () -> Unit,
    onBack: () -> Unit,
) {
    val name = displayName(r)
    val (tag, kind) = actionTag(r)
    val hasNumber = Phone.key(r.number) != null

    Column(
        Modifier.fillMaxSize().background(C.Surface).systemBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
    ) {
        Box(
            Modifier.padding(top = 8.dp, bottom = 14.dp).size(40.dp).clip(CircleShape).background(C.Card)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Ic.Back, contentDescription = "Back", tint = C.Ink, modifier = Modifier.size(20.dp))
        }
        Text(name.ifEmpty { displayNumber(r) }, style = T.display)
        if (name.isNotEmpty()) Text(displayNumber(r), style = T.body, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag(tag, kind)
            outcomeText(outcome, r)?.let { Tag(it, TagKind.Grey) }
        }

        GroupLabel("Why")
        CardBox {
            Text(reasonText(r), style = T.rowTitle, modifier = Modifier.padding(vertical = 15.dp))
        }

        GroupLabel("What the phone knew")
        CardBox {
            Fact("Time", DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(r.id)))
            RowDivider()
            Fact("Name from carrier", r.carrierName.ifBlank { "None sent" })
            RowDivider()
            Fact("Name Pixel showed", r.pixelRaw.ifBlank { "Not seen" })
            RowDivider()
            Fact("Caller ID check", verificationText(r.verification))
            RowDivider()
            Fact(
                "FTC complaints, 30 days",
                when {
                    r.ftcReports == 0 -> "None"
                    r.ftcDebt -> "${r.ftcReports}, including debt or loan calls"
                    else -> "${r.ftcReports}"
                },
            )
        }

        if (r.events.isNotEmpty()) {
            GroupLabel("Timeline")
            CardBox {
                r.events.forEachIndexed { i, ev ->
                    if (i > 0) RowDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(seconds(ev.at), style = T.caption, modifier = Modifier.width(52.dp))
                        Text(ev.text, style = T.small.copy(color = C.Ink), modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (hasNumber) {
            GroupLabel("Next time")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Choice("Let it ring", trusted, Modifier.weight(1f)) { if (trusted) onForget() else onTrust() }
                Choice("Block", blocked, Modifier.weight(1f)) { if (blocked) onForget() else onBlock() }
            }
            Text(
                if (!trusted && !blocked) "Optional. Unbothered also learns on its own when you call back or talk for 30 seconds."
                else "Tap again to undo.",
                style = T.small, modifier = Modifier.padding(top = 10.dp, start = 6.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

private fun seconds(ms: Long): String = if (ms < 0) "0.0s" else "%.1fs".format(ms / 1000.0)

private fun verificationText(v: String) = when (v) {
    "PASSED" -> "Passed"
    "FAILED" -> "Failed (number was faked)"
    "NOT_VERIFIED" -> "Not checked by the carrier"
    else -> "Not available"
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = T.small, modifier = Modifier.weight(1f))
        Text(value, style = T.rowTitle.copy(fontSize = T.small.fontSize), modifier = Modifier.weight(1.3f))
    }
}

@Composable
private fun Choice(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(16.dp)).background(if (on) C.Ink else C.Card).clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = T.rowTitle.copy(color = if (on) Color.White else C.Ink))
    }
}
