package app.unbothered

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** One line in the activity log. */
data class LogEntry(
    val time: Long,
    val kind: String,     // "CALL" or "VOICEMAIL"
    val who: String,      // phone number or notification title
    val text: String,     // transcript text, if any
    val verdict: String,  // REJECTED, SILENCED, ALLOWED (repeat caller), FILTERED, DELIVERED
) {
    fun toJson(): JSONObject = JSONObject()
        .put("t", time).put("k", kind).put("w", who).put("x", text).put("v", verdict)

    companion object {
        const val CALL = "CALL"
        const val VOICEMAIL = "VOICEMAIL"

        fun fromJson(o: JSONObject) =
            LogEntry(o.optLong("t"), o.optString("k"), o.optString("w"), o.optString("x"), o.optString("v"))
    }
}

/** This week's counts for the Home screen. */
data class Week(val sentToVoicemail: Int, val loanOffersHidden: Int, val realVoicemails: Int)

/** Settings and the activity log, kept in SharedPreferences. */
object Store {
    private const val PREFS = "unbothered"
    private const val KEY_LOG = "log"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_REJECT = "reject_mode"
    private const val KEY_REPEAT = "allow_repeat"
    private const val KEY_FILTER_VM = "filter_voicemail"
    private const val KEY_ONBOARDED = "onboarded"
    private const val KEY_CUSTOM = "custom_phrases"
    private const val KEY_DISABLED = "disabled_phrases"
    private const val MAX_LOG = 300
    private const val WEEK_MS = 7 * 24 * 60 * 60 * 1000L

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(c: Context) = prefs(c).getBoolean(KEY_ENABLED, true)
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_ENABLED, v).apply()

    /** true = reject the call (carrier usually sends it to voicemail); false = let it ring silently. */
    fun rejectMode(c: Context) = prefs(c).getBoolean(KEY_REJECT, true)
    fun setRejectMode(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_REJECT, v).apply()

    /** A second call from the same unknown number within a few minutes rings through. */
    fun allowRepeat(c: Context) = prefs(c).getBoolean(KEY_REPEAT, true)
    fun setAllowRepeat(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_REPEAT, v).apply()

    /** Hide voicemails that read like loan offers. */
    fun filterVoicemail(c: Context) = prefs(c).getBoolean(KEY_FILTER_VM, true)
    fun setFilterVoicemail(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_FILTER_VM, v).apply()

    fun onboarded(c: Context) = prefs(c).getBoolean(KEY_ONBOARDED, false)
    fun setOnboarded(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_ONBOARDED, v).apply()

    // ---- filter phrases ----

    fun customPhrases(c: Context): Set<String> = prefs(c).getStringSet(KEY_CUSTOM, emptySet())!!.toSortedSet()

    fun addPhrase(c: Context, phrase: String) {
        val p = phrase.trim().lowercase().replace(Regex("\\s+"), " ")
        if (p.isEmpty()) return
        prefs(c).edit().putStringSet(KEY_CUSTOM, HashSet(customPhrases(c) + p)).apply()
    }

    fun removePhrase(c: Context, phrase: String) =
        prefs(c).edit().putStringSet(KEY_CUSTOM, HashSet(customPhrases(c) - phrase)).apply()

    fun disabledPhrases(c: Context): Set<String> = prefs(c).getStringSet(KEY_DISABLED, emptySet())!!.toSet()

    fun toggleBuiltIn(c: Context, phrase: String) {
        val now = disabledPhrases(c)
        val next = if (phrase in now) now - phrase else now + phrase
        prefs(c).edit().putStringSet(KEY_DISABLED, HashSet(next)).apply()
    }

    // ---- log ----

    @Synchronized
    fun log(c: Context, entry: LogEntry) {
        val old = JSONArray(prefs(c).getString(KEY_LOG, "[]"))
        val out = JSONArray().put(entry.toJson())
        for (i in 0 until minOf(old.length(), MAX_LOG - 1)) out.put(old.get(i))
        prefs(c).edit().putString(KEY_LOG, out.toString()).apply()
    }

    @Synchronized
    fun entries(c: Context): List<LogEntry> {
        val arr = JSONArray(prefs(c).getString(KEY_LOG, "[]"))
        return (0 until arr.length()).map { LogEntry.fromJson(arr.getJSONObject(it)) }
    }

    @Synchronized
    fun clearLog(c: Context) = prefs(c).edit().remove(KEY_LOG).apply()

    fun week(c: Context): Week {
        val since = System.currentTimeMillis() - WEEK_MS
        val recent = entries(c).filter { it.time >= since }
        return Week(
            sentToVoicemail = recent.count { it.kind == LogEntry.CALL && (it.verdict == "REJECTED" || it.verdict == "SILENCED") },
            loanOffersHidden = recent.count { it.kind == LogEntry.VOICEMAIL && it.verdict == "FILTERED" },
            realVoicemails = recent.count { it.kind == LogEntry.VOICEMAIL && it.verdict == "DELIVERED" },
        )
    }

    /** True if this number was sent away within [withinMs] (used for the repeat-caller rule). */
    fun recentlyRejected(c: Context, number: String, withinMs: Long): Boolean {
        val key = digits(number)
        if (key.isEmpty()) return false
        val cutoff = System.currentTimeMillis() - withinMs
        return entries(c).any {
            it.kind == LogEntry.CALL && (it.verdict == "REJECTED" || it.verdict == "SILENCED") &&
                it.time >= cutoff && digits(it.who) == key
        }
    }

    private fun digits(s: String): String = s.filter { it.isDigit() }.takeLast(10)

    // ---- change notifications for the UI ----

    fun listen(c: Context, onChange: () -> Unit): SharedPreferences.OnSharedPreferenceChangeListener {
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
        prefs(c).registerOnSharedPreferenceChangeListener(l)
        return l
    }

    fun unlisten(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs(c).unregisterOnSharedPreferenceChangeListener(l)
}
