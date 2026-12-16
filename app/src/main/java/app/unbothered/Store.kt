package app.unbothered

import android.content.Context
import android.content.SharedPreferences
import app.unbothered.core.Action
import app.unbothered.core.Reason
import app.unbothered.core.Settings
import app.unbothered.core.UnknownMode
import org.json.JSONArray
import org.json.JSONObject

/** One screened call, with everything we knew about it (shown on the call's detail screen). */
data class CallRecord(
    val id: Long,                  // time the call arrived, ms
    val number: String,            // as presented, or "" for private
    val action: Action,
    val reason: Reason,
    val carrierName: String = "",  // name the carrier sent with the call
    val pixelName: String = "",    // name Pixel showed on its incoming-call notification
    val pixelRaw: String = "",     // that notification's title and text, for diagnostics
    val verification: String = "", // caller ID check result
    val ftcReports: Int = 0,
    val ftcDebt: Boolean = false,
    val hungUp: Boolean = false,   // Unbothered ended the call after Pixel labeled it spam
    val events: List<Event> = emptyList(),
) {
    /** One step in the call's timeline: milliseconds after the call arrived, and what happened. */
    data class Event(val at: Long, val text: String)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("n", number).put("a", action.name).put("r", reason.name)
        .put("cn", carrierName).put("pn", pixelName).put("px", pixelRaw).put("v", verification)
        .put("fr", ftcReports).put("fd", ftcDebt).put("hu", hungUp)
        .put("ev", JSONArray().also { a -> events.forEach { a.put(JSONArray().put(it.at).put(it.text)) } })

    companion object {
        fun fromJson(o: JSONObject) = CallRecord(
            id = o.optLong("id"),
            number = o.optString("n"),
            action = runCatching { Action.valueOf(o.optString("a")) }.getOrDefault(Action.SILENT),
            reason = runCatching { Reason.valueOf(o.optString("r")) }.getOrDefault(Reason.UNKNOWN),
            carrierName = o.optString("cn"),
            pixelName = o.optString("pn"),
            pixelRaw = o.optString("px"),
            verification = o.optString("v"),
            ftcReports = o.optInt("fr"),
            ftcDebt = o.optBoolean("fd"),
            hungUp = o.optBoolean("hu"),
            events = o.optJSONArray("ev")?.let { a ->
                (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.let { Event(it.optLong(0), it.optString(1)) } }
            }.orEmpty(),
        )
    }
}

data class Week(val silenced: Int, val declined: Int, val rang: Int)

/** Settings, learned lists and the call log, kept in SharedPreferences. */
object Store {
    private const val PREFS = "unbothered"
    private const val KEY_LOG = "calls_v2"
    private const val KEY_SCREENING = "enabled"
    private const val KEY_UNKNOWN = "unknown_mode"
    private const val KEY_PRIVATE_DECLINE = "private_decline"
    private const val KEY_REPEAT = "allow_repeat"
    private const val KEY_EXPECTED = "expected_calls"
    private const val KEY_NAMES = "recognized_names"
    private const val KEY_FTC = "use_ftc"
    private const val KEY_HANG_UP = "hang_up_spam"
    private const val KEY_ONBOARDED = "onboarded_v2"
    private const val KEY_TRUSTED = "trusted"
    private const val KEY_BLOCKED = "blocked"
    private const val KEY_FLAGGED = "pixel_flagged"
    private const val KEY_DELIVERY_UNTIL = "delivery_until"
    private const val KEY_DELIVERY_WHY = "delivery_why"
    private const val MAX_LOG = 400
    private const val WEEK_MS = 7 * 24 * 60 * 60 * 1000L

    fun prefs(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---- settings ----

    fun settings(c: Context): Settings {
        val p = prefs(c)
        return Settings(
            screening = p.getBoolean(KEY_SCREENING, true),
            unknown = runCatching { UnknownMode.valueOf(p.getString(KEY_UNKNOWN, null) ?: "SILENT") }
                .getOrDefault(UnknownMode.SILENT),
            privateDecline = p.getBoolean(KEY_PRIVATE_DECLINE, false),
            repeatRings = p.getBoolean(KEY_REPEAT, true),
            expectedCalls = p.getBoolean(KEY_EXPECTED, true),
            recognizedNamesRing = p.getBoolean(KEY_NAMES, true),
            useFtc = p.getBoolean(KEY_FTC, true),
            hangUpSpam = p.getBoolean(KEY_HANG_UP, true),
        )
    }

    fun setScreening(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_SCREENING, v).apply()
    fun setUnknown(c: Context, v: UnknownMode) = prefs(c).edit().putString(KEY_UNKNOWN, v.name).apply()
    fun setPrivateDecline(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_PRIVATE_DECLINE, v).apply()
    fun setRepeat(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_REPEAT, v).apply()
    fun setExpectedCalls(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_EXPECTED, v).apply()
    fun setRecognizedNames(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_NAMES, v).apply()
    fun setUseFtc(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_FTC, v).apply()
    fun setHangUpSpam(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_HANG_UP, v).apply()

    fun onboarded(c: Context) = prefs(c).getBoolean(KEY_ONBOARDED, false)
    fun setOnboarded(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_ONBOARDED, v).apply()

    // ---- your overrides (optional; the app learns most things on its own) ----

    private fun numbers(c: Context, key: String): Set<String> = prefs(c).getStringSet(key, emptySet())!!.toSet()

    fun isTrusted(c: Context, number: Long?) = number != null && number.toString() in numbers(c, KEY_TRUSTED)
    fun isBlocked(c: Context, number: Long?) = number != null && number.toString() in numbers(c, KEY_BLOCKED)

    /** Numbers Pixel labeled as spam on an earlier call: declined from then on. */
    fun isFlagged(c: Context, number: Long?) = number != null && number.toString() in numbers(c, KEY_FLAGGED)

    fun flag(c: Context, number: Long) =
        prefs(c).edit().putStringSet(KEY_FLAGGED, HashSet(numbers(c, KEY_FLAGGED) + number.toString())).apply()

    fun trust(c: Context, number: Long) = prefs(c).edit()
        .putStringSet(KEY_TRUSTED, HashSet(numbers(c, KEY_TRUSTED) + number.toString()))
        .putStringSet(KEY_BLOCKED, HashSet(numbers(c, KEY_BLOCKED) - number.toString()))
        .putStringSet(KEY_FLAGGED, HashSet(numbers(c, KEY_FLAGGED) - number.toString()))
        .apply()

    fun block(c: Context, number: Long) = prefs(c).edit()
        .putStringSet(KEY_BLOCKED, HashSet(numbers(c, KEY_BLOCKED) + number.toString()))
        .putStringSet(KEY_TRUSTED, HashSet(numbers(c, KEY_TRUSTED) - number.toString()))
        .apply()

    fun forget(c: Context, number: Long) = prefs(c).edit()
        .putStringSet(KEY_BLOCKED, HashSet(numbers(c, KEY_BLOCKED) - number.toString()))
        .putStringSet(KEY_TRUSTED, HashSet(numbers(c, KEY_TRUSTED) - number.toString()))
        .putStringSet(KEY_FLAGGED, HashSet(numbers(c, KEY_FLAGGED) - number.toString()))
        .apply()

    // ---- ride or delivery in progress ----

    fun deliveryUntil(c: Context): Long = prefs(c).getLong(KEY_DELIVERY_UNTIL, 0L)
    fun deliveryWhy(c: Context): String = prefs(c).getString(KEY_DELIVERY_WHY, "") ?: ""
    fun deliveryActive(c: Context) = deliveryUntil(c) > System.currentTimeMillis()

    fun openDeliveryWindow(c: Context, until: Long, why: String) {
        if (until <= deliveryUntil(c)) return
        prefs(c).edit().putLong(KEY_DELIVERY_UNTIL, until).putString(KEY_DELIVERY_WHY, why).apply()
    }

    fun closeDeliveryWindow(c: Context) = prefs(c).edit().remove(KEY_DELIVERY_UNTIL).remove(KEY_DELIVERY_WHY).apply()

    // ---- call log ----

    @Synchronized
    fun record(c: Context, r: CallRecord) {
        val old = JSONArray(prefs(c).getString(KEY_LOG, "[]"))
        val out = JSONArray().put(r.toJson())
        for (i in 0 until minOf(old.length(), MAX_LOG - 1)) out.put(old.get(i))
        prefs(c).edit().putString(KEY_LOG, out.toString()).apply()
    }

    @Synchronized
    fun update(c: Context, id: Long, change: (CallRecord) -> CallRecord) {
        val arr = JSONArray(prefs(c).getString(KEY_LOG, "[]"))
        for (i in 0 until arr.length()) {
            val r = CallRecord.fromJson(arr.getJSONObject(i))
            if (r.id == id) {
                arr.put(i, change(r).toJson())
                prefs(c).edit().putString(KEY_LOG, arr.toString()).apply()
                return
            }
        }
    }

    /** Adds a step to a call's timeline (kept to the first 40 steps). */
    fun event(c: Context, id: Long, text: String) = update(c, id) { r ->
        if (r.events.size >= 40) r else r.copy(events = r.events + CallRecord.Event(System.currentTimeMillis() - id, text))
    }

    @Synchronized
    fun calls(c: Context): List<CallRecord> {
        val arr = JSONArray(prefs(c).getString(KEY_LOG, "[]"))
        return (0 until arr.length()).map { CallRecord.fromJson(arr.getJSONObject(it)) }
    }

    @Synchronized
    fun clearCalls(c: Context) = prefs(c).edit().remove(KEY_LOG).apply()

    fun week(c: Context): Week {
        val since = System.currentTimeMillis() - WEEK_MS
        val recent = calls(c).filter { it.id >= since }
        return Week(
            silenced = recent.count { it.action == Action.SILENT },
            declined = recent.count { it.action == Action.DECLINE },
            rang = recent.count { it.action == Action.RING },
        )
    }

    /** Was this number screened (silenced or declined) in the last [withinMs]? */
    fun screenedRecently(c: Context, number: Long?, withinMs: Long): Boolean {
        if (number == null) return false
        val cutoff = System.currentTimeMillis() - withinMs
        return calls(c).any {
            it.id >= cutoff && it.action != Action.RING && app.unbothered.core.Phone.key(it.number) == number
        }
    }

    // ---- change notifications for the UI ----

    fun listen(c: Context, onChange: () -> Unit): SharedPreferences.OnSharedPreferenceChangeListener {
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
        prefs(c).registerOnSharedPreferenceChangeListener(l)
        return l
    }

    fun unlisten(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs(c).unregisterOnSharedPreferenceChangeListener(l)
}
