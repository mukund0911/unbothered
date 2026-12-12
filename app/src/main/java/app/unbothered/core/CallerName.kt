package app.unbothered.core

/**
 * Decides whether a caller name (from the carrier, or the name Pixel shows) looks like a real
 * business or person, as opposed to a placeholder that spam calls tend to carry.
 */
object CallerName {

    private val GENERIC = listOf(
        "wireless caller", "wireless", "unknown", "unavailable", "private", "restricted",
        "anonymous", "no caller id", "blocked", "spam", "scam", "fraud", "suspected", "likely",
        "risk", "telemarketer", "telemarketing", "robocall", "potential", "toll free", "tollfree",
        "out of area", "incoming call", "caller", "cell phone", "mobile", "landline", "voip",
        "united states", "usa", "calling", "nomorobo",
    )

    private val US_STATES = setOf(
        "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "DC", "FL", "GA", "HI", "ID", "IL", "IN",
        "IA", "KS", "KY", "LA", "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH",
        "NJ", "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT",
        "VT", "VA", "WA", "WV", "WI", "WY", "PR",
    )

    fun looksReal(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val n = name.trim()
        // Just a number, or mostly digits and punctuation.
        val letters = n.count { it.isLetter() }
        if (letters < 3) return false
        if (n.count { it.isDigit() } >= 5) return false

        val lower = n.lowercase()
        val words = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val joined = words.joinToString(" ")
        if (GENERIC.any { g -> joined == g || Regex("\\b" + Regex.escape(g) + "\\b").containsMatchIn(joined) }) return false

        // Carrier location-only names: "SEATTLE WA", "Seattle, WA", "WA".
        val parts = n.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
        // "CO" and "IN" are skipped: they end plenty of business names ("ACME PLUMBING CO").
        val last = parts.lastOrNull()?.uppercase()
        if (parts.size in 2..4 && last != null && last.length == 2 && last in US_STATES && last != "CO" && last != "IN") return false
        return true
    }
}
