package app.unbothered.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.unbothered.Access

/** First-run checklist. Each step is one tap; Continue works even with steps left. */
@Composable
fun SetupScreen(
    access: Access,
    onScreening: () -> Unit,
    onPermissions: () -> Unit,
    onVoicemailAlerts: () -> Unit,
    onAppInfo: () -> Unit,
    onContinue: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(C.Surface).systemBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            AppIcon(112.dp)
            Spacer(Modifier.height(26.dp))
            Text("Calls you don't know\ncan wait.", style = T.display, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(
                "Unknown numbers go to voicemail. Loan pitches disappear. Real messages still reach you.",
                style = T.body, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(28.dp))
            CardBox {
                Step("Screen calls", "Make this your call screening app", access.screening, onScreening)
                RowDivider()
                Step("Know your people", "Contacts always ring through", access.contacts, onPermissions)
                RowDivider()
                Step("Read voicemail alerts", "To spot loan offers in transcripts", access.voicemailAlerts, onVoicemailAlerts)
                RowDivider()
                Step("Notify me", "Only for voicemails that matter", access.notifications, onPermissions)
            }
            if (!access.voicemailAlerts) {
                Text(
                    "Voicemail alerts greyed out? Open App info, tap ⋮, then Allow restricted settings.",
                    style = T.small, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp, start = 12.dp, end = 12.dp),
                )
                Text("Open App info", style = T.link, modifier = Modifier.clickable(onClick = onAppInfo).padding(8.dp))
            }
            Spacer(Modifier.height(18.dp))
            Progress(4 - access.missing, 4)
            Spacer(Modifier.height(24.dp))
        }
        Box(
            Modifier.padding(horizontal = 22.dp, vertical = 16.dp).fillMaxWidth()
                .clip(RoundedCornerShape(18.dp)).background(C.Ink).clickable(onClick = onContinue)
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (access.all) "Continue" else "Continue for now", style = T.button)
        }
    }
}

@Composable
private fun Step(title: String, subtitle: String, done: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !done, onClick = onClick).padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (done) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(C.Sky), contentAlignment = Alignment.Center) {
                Icon(Ic.Check, contentDescription = "Done", tint = C.Ink, modifier = Modifier.size(14.dp))
            }
        } else {
            Box(Modifier.size(26.dp).border(2.dp, C.Off, CircleShape))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = T.rowTitle)
            Text(subtitle, style = T.small)
        }
        if (!done) Text("Allow", style = T.link)
    }
}

@Composable
private fun Progress(done: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { i ->
            Box(
                Modifier.width(22.dp).height(5.dp).clip(CircleShape)
                    .background(if (i < done) C.Sky else Color(0xFFD5DAE6)),
            )
        }
    }
}
