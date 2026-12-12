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
import app.unbothered.CallRecord
import app.unbothered.History
import app.unbothered.Week
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(
    padding: PaddingValues,
    access: Access,
    screeningOn: Boolean,
    week: Week,
    deliveryUntil: Long,
    deliveryWhy: String,
    recent: List<CallRecord>,
    outcomes: Map<Long, History.Result>,
    onFinishSetup: () -> Unit,
    onEndDelivery: () -> Unit,
    onOpen: (CallRecord) -> Unit,
    onSeeAll: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = 22.dp, end = 22.dp,
            top = 8.dp,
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
        if (!access.all) item { SetupBanner(access.missing, onFinishSetup) }
        if (deliveryUntil > System.currentTimeMillis()) item { DeliveryCard(deliveryUntil, deliveryWhy, onEndDelivery) }
        item { Hero(week.silenced + week.declined, screeningOn && access.screening) }
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Stat(week.silenced, "Rang\nsilently", Modifier.weight(1f))
                Stat(week.declined, "Declined", Modifier.weight(1f))
                Stat(week.rang, "Let\nthrough", Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
                Text("Recent", style = T.section, modifier = Modifier.weight(1f))
                if (recent.isNotEmpty()) Text("See all", style = T.link, modifier = Modifier.clickable(onClick = onSeeAll))
            }
        }
        item {
            CardBox {
                if (recent.isEmpty()) {
                    Text(
                        "Quiet so far. Calls from numbers you haven't saved will show up here, with the reason for each decision.",
                        style = T.small, modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    recent.forEachIndexed { i, r ->
                        if (i > 0) RowDivider()
                        CallRow(r, outcomes[r.id]) { onOpen(r) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(kept: Int, on: Boolean) {
    val title = when (kept) {
        0 -> "Nothing has\nbothered you"
        1 -> "1 call kept\nout of earshot"
        else -> "$kept calls kept\nout of earshot"
    }
    val sub = if (kept == 0) "Calls from strangers ring silently or get declined. People you know ring as usual."
    else "Silenced or declined this week. People you know rang as usual."
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(C.Sky)) {
        ShadesGlyph(
            Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = 16.dp).width(96.dp).height(48.dp),
            color = Color.White.copy(alpha = 0.28f), glint = null,
        )
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 20.dp)) {
            Text("THIS WEEK", style = T.overline.copy(color = C.Ink.copy(alpha = 0.6f)))
            Text(title, style = T.heroTitle, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
            Text(sub, style = T.body.copy(color = C.Ink.copy(alpha = 0.72f)), modifier = Modifier.padding(end = 40.dp))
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
private fun DeliveryCard(until: Long, why: String, onEnd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp)).background(C.Card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(Ic.Box, C.GreenSoft, C.Green)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Ride or delivery in progress", style = T.rowTitle)
            Text(
                "Unknown callers ring until ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(until))}" +
                    if (why.isNotBlank()) " · $why" else "",
                style = T.small, maxLines = 2,
            )
        }
        Text("End", style = T.link, modifier = Modifier.clickable(onClick = onEnd).padding(8.dp))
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
