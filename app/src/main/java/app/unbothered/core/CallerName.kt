package app.unbothered.core

/**
 * Reads caller names: from the carrier, and from Pixel's incoming-call screen.
 */
object CallerName {

    // Words Pixel and carriers use to label spam. Seeing any of them on the incoming-call screen
    // means "don't ring this, and decline it next time".
    private val SPAM = listOf(
        "spam", "scam", "fraud", "suspected", "suspicious", "robocall", "robo call", "telemarketer",
        "telemarketing", "likely spam", "potential spam", "spam risk", "scam likely", "nuisance",
    )

    // Placeholders that say nothing about who is calling.
    private val GENERIC = listOf(
        "wireless caller", "wireless", "unknown", "unavailable", "private", "restricted",
        "anonymous", "no caller id", "blocked", "risk", "toll free", "tollfree", "out of area",
        "incoming call", "incoming", "caller", "cell phone", "mobile", "landline", "voip",
        "united states", "usa", "calling", "screening", "call screen", "nomorobo", "likely", "potential",
    )

    // Places a caller-ID screen may show before (or instead of) a name.
    private val PLACES = listOf(
        "alabama", "alaska", "arizona", "arkansas", "california", "colorado", "connecticut", "delaware",
        "district of columbia", "florida", "georgia", "hawaii", "idaho", "illinois", "indiana", "iowa",
        "kansas", "kentucky", "louisiana", "maine", "maryland", "massachusetts", "michigan", "minnesota",
        "mississippi", "missouri", "montana", "nebraska", "nevada", "new hampshire", "new jersey",
        "new mexico", "new york", "north carolina", "north dakota", "ohio", "oklahoma", "oregon",
        "pennsylvania", "rhode island", "south carolina", "south dakota", "tennessee", "texas", "utah",
        "vermont", "virginia", "washington", "west virginia", "wisconsin", "wyoming", "puerto rico",
        "ontario", "quebec", "british columbia", "alberta", "manitoba", "saskatchewan", "nova scotia",
        "new brunswick", "newfoundland", "prince edward island", "yukon", "nunavut", "northwest territories",
        "canada", "mexico", "united kingdom", "india",
    )

    private val CA_PROVINCES = setOf("ON", "QC", "BC", "AB", "MB", "SK", "NS", "NB", "NL", "PE", "YT", "NT", "NU")

    private val US_STATES = setOf(
        "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "DC", "FL", "GA", "HI", "ID", "IL", "IN",
        "IA", "KS", "KY", "LA", "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH",
        "NJ", "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT",
        "VT", "VA", "WA", "WV", "WI", "WY", "PR",
    )

    private fun words(s: String) = s.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.joinToString(" ")

    private fun hasPhrase(joined: String, phrases: List<String>) =
        phrases.any { p -> Regex("\\b" + Regex.escape(p) + "\\b").containsMatchIn(joined) }

    /** Does any of this text carry a spam label? */
    fun isSpamLabel(text: String?): Boolean = !text.isNullOrBlank() && hasPhrase(words(text), SPAM)

    /** Does this look like a real business or person rather than a placeholder? */
    fun looksReal(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val n = name.trim()
        if (n.count { it.isLetter() } < 3) return false
        if (n.count { it.isDigit() } >= 5) return false
        val joined = words(n)
        if (hasPhrase(joined, SPAM) || hasPhrase(joined, GENERIC)) return false
        // Just a place: "Minnesota", "Quebec", "New York".
        if (joined in PLACES) return false

        // Carrier location-only names: "SEATTLE WA", "Seattle, WA". "CO" and "IN" are skipped:
        // they end plenty of business names ("ACME PLUMBING CO").
        val parts = n.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
        val last = parts.lastOrNull()?.uppercase()
        if (parts.size in 2..4 && last != null && last.length == 2 && last != "CO" && last != "IN" &&
            (last in US_STATES || last in CA_PROVINCES)
        ) return false
        // "Toronto, Ontario", "Springfield, Illinois".
        if (n.contains(",") && PLACES.any { joined.endsWith(" $it") }) return false
        return true
    }
}

/**
 * Reads ride and delivery notifications. Couriers and drivers call from masked numbers that
 * change every trip, so the only way to expect their call is to know a trip is in progress.
 */
object ExpectedCalls {
    enum class Signal { NONE, UNTIL_MIDNIGHT, FOR_AN_HOUR, CLOSE }

    private val TODAY = listOf(
        "out for delivery", "arriving today", "arrives today", "delivery today", "delivered today",
        "scheduled for delivery today", "expected today", "arriving by",
    )

    // A ride finishing. Checked before FOR_AN_HOUR so "you've arrived" isn't read as a driver arriving.
    private val RIDE_DONE = listOf(
        "you ve arrived", "you have arrived", "trip complete", "trip completed", "trip ended",
        "thanks for riding", "rate your trip", "rate your ride", "rate your driver", "how was your trip",
        "how was your ride",
    )

    private val SOON = listOf(
        "arriving soon", "arriving in", "on the way", "on its way", "is nearby", "is near", "nearby",
        "driver is", "driver has arrived", "your driver", "is here", "is outside", "your dasher",
        "your shopper", "your courier", "courier is", "is approaching", "about to arrive",
        "almost there", "will call you", "is calling you", "picked up your order", "heading to you",
        "heading your way",
    )

    // "Delivered" only when it reports a finished delivery, not "will be delivered Tuesday".
    private val DONE = listOf(
        "was delivered", "been delivered", "package delivered", "order delivered", "delivered to your",
        "enjoy your meal", "enjoy your order", "order complete", "order completed",
        "rate your order", "rate your delivery", "was dropped off",
    )

    fun classify(text: String?): Signal {
        if (text.isNullOrBlank()) return Signal.NONE
        val t = " " + text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        fun any(list: List<String>) = list.any { " $it " in t }
        return when {
            any(TODAY) -> Signal.UNTIL_MIDNIGHT
            any(RIDE_DONE) -> Signal.CLOSE
            any(SOON) -> Signal.FOR_AN_HOUR
            any(DONE) || t.startsWith(" delivered ") -> Signal.CLOSE
            else -> Signal.NONE
        }
    }
}
