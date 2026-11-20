package app.unbothered.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.unbothered.Access

data class SettingsState(
    val screening: Boolean,
    val reject: Boolean,
    val repeat: Boolean,
    val filterVoicemail: Boolean,
    val activePhrases: List<String>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    padding: PaddingValues,
    s: SettingsState,
    access: Access,
    onScreening: (Boolean) -> Unit,
    onReject: (Boolean) -> Unit,
    onRepeat: (Boolean) -> Unit,
    onFilterVoicemail: (Boolean) -> Unit,
    onPhrases: () -> Unit,
    onSetup: () -> Unit,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp),
    ) {
        Text("Settings", style = T.display, modifier = Modifier.padding(bottom = 18.dp))

        CardBox {
            SettingRow("Screening", "Unknown numbers never ring") { Toggle(s.screening, onScreening) }
        }

        GroupLabel("Unknown callers")
        CardBox {
            SettingRow(
                "What happens",
                "Rejected calls usually go to voicemail. Pick Ring silently if your carrier plays a busy tone.",
                below = {
                    Segmented(
                        left = "Send to voicemail", right = "Ring silently",
                        leftSelected = s.reject, onSelect = onReject,
                    )
                },
            )
            RowDivider()
            SettingRow("Let repeat callers through", "A second call within 5 minutes rings") { Toggle(s.repeat, onRepeat) }
        }

        GroupLabel("Voicemail filter")
        CardBox {
            SettingRow(
                "Hide loan offers",
                "Matched on the voicemail transcript",
                below = {
                    FlowRow(
                        Modifier.padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val first = s.activePhrases.take(3)
                        first.forEach { Chip(it) }
                        val more = s.activePhrases.size - first.size
                        if (more > 0) Chip("+$more")
                    }
                },
            ) { Toggle(s.filterVoicemail, onFilterVoicemail) }
            RowDivider()
            SettingRow("Filter phrases", "Add your own, or switch built-in ones off", onClick = onPhrases) {
                Icon(Ic.Chevron, contentDescription = null, tint = C.Faint, modifier = Modifier.size(20.dp))
            }
        }

        GroupLabel("Permissions")
        CardBox {
            SettingRow(
                "Setup",
                if (access.all) "Everything is allowed" else if (access.missing == 1) "1 step left" else "${access.missing} steps left",
                onClick = onSetup,
            ) {
                Icon(Ic.Chevron, contentDescription = null, tint = C.Faint, modifier = Modifier.size(20.dp))
            }
        }

        Text(
            "Everything runs on this phone. Nothing is recorded or sent anywhere.",
            style = T.small, modifier = Modifier.padding(top = 18.dp, start = 6.dp, end = 6.dp),
        )
    }
}

@Composable
private fun Segmented(left: String, right: String, leftSelected: Boolean, onSelect: (Boolean) -> Unit) {
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Surface).padding(3.dp),
    ) {
        for ((label, isLeft) in listOf(left to true, right to false)) {
            val on = leftSelected == isLeft
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable { onSelect(isLeft) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = T.rowTitle.copy(fontSize = T.small.fontSize, color = if (on) C.Ink else C.Muted))
            }
        }
    }
}
