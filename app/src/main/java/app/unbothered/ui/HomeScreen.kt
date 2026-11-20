package app.unbothered.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.unbothered.Access
import app.unbothered.LogEntry
import app.unbothered.Week

@Composable
fun HomeScreen(
    padding: PaddingValues,
    access: Access,
    screeningOn: Boolean,
    week: Week,
    recent: List<LogEntry>,
    onFinishSetup: () -> Unit,
    onSeeAll: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 22.dp, end = 22.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                ShadesGlyph(Modifier.width(28.dp).height(14.dp), color = C.Ink, glint = Color.White)
                Spacer(Modifier.width(10.dp))
                Text("Unbothered", style = T.brand)
            }
        }
        if (!access.all) {
            item { SetupBanner(access.missing, onFinishSetup) }
        }
        item { Hero(week.sentToVoicemail, screeningOn && access.screening) }
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Stat(week.sentToVoicemail, "Sent to\nvoicemail", Modifier.weight(1f))
                Stat(week.loanOffersHidden, "Loan offers\nhidden", Modifier.weight(1f))
                Stat(week.realVoicemails, "Real\nvoicemails", Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
                Text("Recent", style = T.section, modifier = Modifier.weight(1f))
                if (recent.isNotEmpty()) {
                    Text("See all", style = T.link, modifier = Modifier.clickable(onClick = onSeeAll))
                }
            }
        }
        item {
            CardBox {
                if (recent.isEmpty()) {
                    Text(
                        "Quiet so far. Calls from unknown numbers and the voicemails they leave will show up here.",
                        style = T.small, modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    recent.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        EntryRow(e)
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(sent: Int, on: Boolean) {
    val title = when (sent) {
        0 -> "Nothing has\nbothered you"
        1 -> "1 call kept\nout of earshot"
        else -> "$sent calls kept\nout of earshot"
    }
    val sub = if (sent == 0) "Unknown callers will go straight to voicemail."
    else "Unknown numbers went to voicemail. You heard none of them."
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(C.Sky)) {
        ShadesGlyph(
            Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = 16.dp).width(96.dp).height(48.dp),
            color = Color.White.copy(alpha = 0.28f), glint = null,
        )
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 20.dp)) {
            Text("THIS WEEK", style = T.overline.copy(color = C.Ink.copy(alpha = 0.6f)))
            Text(title, style = T.heroTitle, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
            Text(sub, style = T.body.copy(color = C.Ink.copy(alpha = 0.72f)), modifier = Modifier.padding(end = 60.dp))
            Row(
                Modifier.padding(top = 16.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.45f))
                    .padding(start = 9.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (on) C.Live else C.Faint))
                Spacer(Modifier.width(8.dp))
                Text(if (on) "Screening on" else "Screening off", style = T.rowTitle.copy(fontSize = T.small.fontSize))
            }
        }
    }
}

@Composable
private fun Stat(n: Int, label: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(C.Card).padding(14.dp)) {
        Text("$n", style = T.stat)
        Text(label, style = T.caption, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun SetupBanner(missing: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp)).background(C.Card)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFFB020)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Finish setup", style = T.rowTitle)
            Text(if (missing == 1) "1 step left" else "$missing steps left", style = T.small)
        }
        Icon(Ic.Chevron, contentDescription = null, tint = C.Faint, modifier = Modifier.size(20.dp))
    }
}
