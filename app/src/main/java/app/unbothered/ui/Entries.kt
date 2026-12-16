package app.unbothered.ui

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.unbothered.CallRecord
import app.unbothered.History
import app.unbothered.core.Action
import app.unbothered.core.Phone
import app.unbothered.core.Reason
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Plain-words explanation of each rule. */
fun reasonText(r: CallRecord): String = when (r.reason) {
    Reason.SCREENING_OFF -> "Screening was off"
    Reason.EMERGENCY_WINDOW -> "You called 911 in the last 48 hours"
    Reason.CONTACT -> "In your contacts"
    Reason.BLOCKED_BY_YOU -> "You blocked this number"
    Reason.FAKED_CALLER_ID -> "Caller ID failed the carrier's check, so the number was faked"
    Reason.TRUSTED_BY_YOU -> "You let this number ring"
    Reason.CALLED_BEFORE -> "You've called this number before"
    Reason.TALKED_BEFORE -> "You've talked to this number before"
    Reason.PIXEL_FLAGGED_BEFORE -> "Pixel labeled this number as spam on an earlier call"
    Reason.FTC_DEBT -> "Reported to the FTC for debt and loan calls"
    Reason.FTC_REPEATED -> "Reported to the FTC ${r.ftcReports} times this month"
    Reason.REPEAT_CALLER -> "Second call within 5 minutes, and Pixel didn't flag it"
    Reason.EXPECTED_CALL -> "A ride or delivery was in progress, and Pixel didn't flag it"
    Reason.RECOGNIZED_NAME -> "Recognized as ${displayName(r).ifEmpty { "a real caller" }}"
    Reason.PIXEL_SPAM -> if (r.hungUp) "Pixel labeled it as spam, so Unbothered hung up. Declined from now on"
        else "Pixel labeled it as spam. This number is declined from now on"
    Reason.FTC_ONCE -> "Reported to the FTC once this month"
    Reason.PRIVATE_NUMBER -> "Private number"
    Reason.UNKNOWN -> "Unknown number"
}

fun actionTag(r: CallRecord): Pair<String, TagKind> = when (r.action) {
    Action.RING -> "Rang" to TagKind.Green
    Action.SILENT -> "Rang silently" to TagKind.Sky
    Action.DECLINE -> "Declined" to TagKind.Grey
}

fun outcomeText(o: History.Result?, r: CallRecord): String? {
    if (r.hungUp) return "Hung up by Unbothered"
    o ?: return null
    return when (o.outcome) {
        History.Outcome.ANSWERED -> "You answered" + if (o.seconds > 0) " · ${duration(o.seconds)}" else ""
        History.Outcome.MISSED -> "Missed"
        // A hang-up shows in the call history as a declined call too.
        History.Outcome.YOU_DECLINED -> "You declined"
        History.Outcome.BLOCKED -> when {
            r.action == Action.DECLINE -> null
            o.blockedBy != null && !o.blockedBy.contains("Unbothered", true) -> "Blocked by ${o.blockedBy}"
            else -> "Blocked by Pixel"
        }
        History.Outcome.VOICEMAIL -> "Left a voicemail"
        History.Outcome.UNKNOWN -> null
    }
}

private fun duration(s: Int) = if (s < 60) "${s}s" else "${s / 60} min"

/** The best name we have: Pixel's, then the carrier's. */
fun displayName(r: CallRecord): String = when {
    r.pixelName.isNotBlank() && Phone.key(r.pixelName) == null -> r.pixelName
    r.carrierName.isNotBlank() -> r.carrierName
    else -> ""
}

fun displayNumber(r: CallRecord) = if (r.number.isBlank()) "Private number" else Phone.pretty(r.number)

fun timeLabel(t: Long): String =
    if (DateUtils.isToday(t)) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(t))
    else SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(t))

fun dayLabel(t: Long): String = when {
    DateUtils.isToday(t) -> "Today"
    DateUtils.isToday(t + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
    else -> SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(t))
}

@Composable
fun CallRow(r: CallRecord, outcome: History.Result?, onClick: () -> Unit) {
    val (tag, kind) = actionTag(r)
    val tile = when (kind) {
        TagKind.Sky -> C.SkySoft to C.SkyDeep
        TagKind.Green -> C.GreenSoft to C.Green
        TagKind.Grey -> C.GreySoft to C.Faint
    }
    val name = displayName(r)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(Ic.Phone, tile.first, tile.second)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name.ifEmpty { displayNumber(r) }, style = T.rowTitle, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(timeLabel(r.id), style = T.caption)
            }
            val sub = listOfNotNull(if (name.isNotEmpty()) displayNumber(r) else null, reasonText(r)).joinToString(" · ")
            Text(
                sub, style = T.small, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp, bottom = 7.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(tag, kind)
                outcomeText(outcome, r)?.let { Tag(it, TagKind.Grey) }
            }
        }
    }
}
