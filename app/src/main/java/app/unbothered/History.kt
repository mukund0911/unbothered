package app.unbothered

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import app.unbothered.core.Phone

/** What the phone's own contacts and call history say about a number. */
object History {
    private const val YEAR_MS = 365L * 24 * 60 * 60 * 1000
    private const val EMERGENCY_WINDOW_MS = 48L * 60 * 60 * 1000
    private const val TALKED_SECONDS = 30
    private const val CALLED_SECONDS = 10

    data class Facts(val calledBefore: Boolean, val talkedBefore: Boolean, val emergencyRecently: Boolean)

    private fun can(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** true/false from Contacts (personal and work profile); null if we can't tell. */
    fun isContact(c: Context, raw: String): Boolean? {
        if (!can(c, Manifest.permission.READ_CONTACTS)) return null
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.ENTERPRISE_CONTENT_FILTER_URI, Uri.encode(raw))
        return try {
            c.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { it.count > 0 } ?: false
        } catch (e: Exception) {
            null
        }
    }

    fun facts(c: Context, number: Long?): Facts {
        if (!can(c, Manifest.permission.READ_CALL_LOG)) return Facts(false, false, false)
        val now = System.currentTimeMillis()
        var called = false
        var talked = false
        var emergency = false
        try {
            c.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DURATION, CallLog.Calls.DATE),
                "${CallLog.Calls.DATE} > ?", arrayOf((now - YEAR_MS).toString()),
                "${CallLog.Calls.DATE} DESC",
            )?.use { cur ->
                while (cur.moveToNext()) {
                    val raw = cur.getString(0)
                    val type = cur.getInt(1)
                    val date = cur.getLong(3)
                    if (type == CallLog.Calls.OUTGOING_TYPE && now - date < EMERGENCY_WINDOW_MS && Phone.isEmergency(raw)) {
                        emergency = true
                    }
                    if (number == null || Phone.key(raw) != number) continue
                    when (type) {
                        // Only calls that connected: a quick callback to check who rang doesn't count.
                        CallLog.Calls.OUTGOING_TYPE -> if (cur.getInt(2) >= CALLED_SECONDS) called = true
                        CallLog.Calls.INCOMING_TYPE -> if (cur.getInt(2) >= TALKED_SECONDS) talked = true
                    }
                }
            }
        } catch (e: Exception) {
            // Fall through with what we have.
        }
        return Facts(called, talked, emergency)
    }

    /** What finally happened to a screened call, from the phone's call history. */
    enum class Outcome { ANSWERED, MISSED, YOU_DECLINED, BLOCKED, VOICEMAIL, UNKNOWN }

    /** @param blockedBy for BLOCKED: the app that blocked it, if Android says. */
    data class Result(val outcome: Outcome, val seconds: Int, val blockedBy: String? = null)

    /** Matches each screened call to its call-history row (same number, within two minutes). */
    fun outcomes(c: Context, records: List<CallRecord>): Map<Long, Result> {
        if (records.isEmpty() || !can(c, Manifest.permission.READ_CALL_LOG)) return emptyMap()
        val oldest = records.minOf { it.id } - 120_000
        data class Row(val key: Long?, val date: Long, val type: Int, val dur: Int, val by: String?)
        val rows = ArrayList<Row>()
        try {
            c.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE, CallLog.Calls.DURATION,
                    CallLog.Calls.CALL_SCREENING_APP_NAME,
                ),
                "${CallLog.Calls.DATE} > ?", arrayOf(oldest.toString()), null,
            )?.use { cur ->
                while (cur.moveToNext()) {
                    rows += Row(Phone.key(cur.getString(0)), cur.getLong(1), cur.getInt(2), cur.getInt(3), cur.getString(4))
                }
            }
        } catch (e: Exception) {
            return emptyMap()
        }
        val out = HashMap<Long, Result>()
        for (r in records) {
            val key = Phone.key(r.number)
            val row = rows.filter { it.key == key && kotlin.math.abs(it.date - r.id) < 120_000 }
                .minByOrNull { kotlin.math.abs(it.date - r.id) } ?: continue
            val outcome = when (row.type) {
                CallLog.Calls.INCOMING_TYPE -> Outcome.ANSWERED
                CallLog.Calls.MISSED_TYPE -> Outcome.MISSED
                CallLog.Calls.REJECTED_TYPE -> Outcome.YOU_DECLINED
                CallLog.Calls.BLOCKED_TYPE -> Outcome.BLOCKED
                CallLog.Calls.VOICEMAIL_TYPE -> Outcome.VOICEMAIL
                else -> Outcome.UNKNOWN
            }
            out[r.id] = Result(outcome, row.dur, row.by?.takeIf { it.isNotBlank() })
        }
        return out
    }
}
