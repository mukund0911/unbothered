package app.unbothered.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import app.unbothered.Access
import app.unbothered.FtcList
import app.unbothered.core.Settings
import app.unbothered.core.UnknownMode
import java.text.NumberFormat

@Composable
fun SettingsScreen(
    padding: PaddingValues,
    s: Settings,
    access: Access,
    ftc: FtcList.Status,
    onScreening: (Boolean) -> Unit,
    onUnknown: (UnknownMode) -> Unit,
    onPrivateDecline: (Boolean) -> Unit,
    onRepeat: (Boolean) -> Unit,
    onExpected: (Boolean) -> Unit,
    onNames: (Boolean) -> Unit,
    onFtc: (Boolean) -> Unit,
    onFtcUpdate: () -> Unit,
    onHangUp: (Boolean) -> Unit,
    onSetup: () -> Unit,
) {
    Column(
        Modifier.padding(top = padding.calculateTopPadding()).verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = padding.calculateBottomPadding() + 24.dp),
    ) {
        Text("Settings", style = T.display, modifier = Modifier.padding(bottom = 18.dp))

        CardBox {
            SettingRow("Screening", "People you know always ring") { Toggle(s.screening, onScreening) }
        }

        GroupLabel("Callers nothing is known about")
        CardBox {
            SettingRow(
                "Unknown numbers",
                "Silent shows the call on screen with no sound. If you don't answer, it goes to voicemail like any missed call.",
                below = {
                    Segmented(
                        listOf("Silent" to UnknownMode.SILENT, "Decline" to UnknownMode.DECLINE, "Ring" to UnknownMode.RING),
                        s.unknown, onUnknown,
                    )
                },
            )
            RowDivider()
            SettingRow(
                "Private numbers",
                "Doctors' offices and hospitals often hide their number.",
                below = { Segmented(listOf("Silent" to false, "Decline" to true), s.privateDecline, onPrivateDecline) },
            )
        }

        GroupLabel("Automatic, unless Pixel or the FTC flags the caller as spam")
        CardBox {
            SettingRow("Ring for recognized names", "If the carrier or Pixel shows a real name, like a business, the call rings") {
                Toggle(s.recognizedNamesRing, onNames)
            }
            RowDivider()
            SettingRow("Rides and deliveries", "While a ride or delivery is in progress, unknown callers ring. Drivers call from changing numbers") {
                Toggle(s.expectedCalls, onExpected)
            }
            RowDivider()
            SettingRow("Second call rings", "If an unknown number calls again within 5 minutes") { Toggle(s.repeatRings, onRepeat) }
        }

        GroupLabel("Spam list")
        CardBox {
            SettingRow(
                "FTC complaints",
                "Declines numbers reported for debt or loan calls, or reported more than once, in the last 30 days",
            ) { Toggle(s.useFtc, onFtc) }
            RowDivider()
            SettingRow(
                "Hang up when Pixel says spam",
                "If Pixel's call screen shows \"Scam likely\" or \"Potential spam\", end the call. Never during another call",
            ) { Toggle(s.hangUpSpam, onHangUp) }
            RowDivider()
            SettingRow(
                "List status",
                when {
                    ftc.updated == 0L && ftc.error.isBlank() -> "Downloading for the first time…"
                    ftc.updated == 0L -> "Couldn't download yet: ${ftc.error}"
                    else -> "${NumberFormat.getIntegerInstance().format(ftc.numbers)} numbers · updated ${timeLabel(ftc.updated)}" +
                        if (ftc.error.isNotBlank()) " · some days failed (${ftc.error})" else ""
                },
                onClick = onFtcUpdate,
            ) {
                Icon(Ic.Refresh, contentDescription = "Update now", tint = C.SkyDeep, modifier = Modifier.size(20.dp))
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
            "Decisions happen on this phone. The only download is the FTC's public complaint list, once a day. " +
                "For Google's own spam list, set the Phone app's Call Screen protection level to Basic.",
            style = T.small, modifier = Modifier.padding(top = 18.dp, start = 6.dp, end = 6.dp),
        )
    }
}

@Composable
private fun <T> Segmented(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Surface).padding(3.dp),
    ) {
        for ((label, value) in options) {
            val on = value == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = app.unbothered.ui.T.rowTitle.copy(fontSize = app.unbothered.ui.T.small.fontSize, color = if (on) C.Ink else C.Muted))
            }
        }
    }
}
