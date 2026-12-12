package app.unbothered.core

/** Phone number helpers. Pure Kotlin so they can be unit tested. */
object Phone {
    /**
     * A comparable key for a number. North American numbers use their 10 digits, so
     * "+1 (206) 555-0182" and "206-555-0182" match. International numbers keep all their digits
     * (so +44 20 7946 0958 never matches 207-946-0958), and short codes keep theirs.
     * Null when there are no digits at all.
     */
    fun key(raw: String?): Long? {
        if (raw == null) return null
        var digits = raw.filter { it.isDigit() }
        if (digits.isEmpty() || digits.length > 18) return null
        val international = raw.trimStart().startsWith("+") && !raw.trimStart().startsWith("+1")
        if (!international && digits.length == 11 && digits[0] == '1') digits = digits.substring(1)
        if (digits.length == 10 && !international) return digits.toLong()
        // Everything else lives above the 10-digit range so it can't collide with US numbers.
        return 10_000_000_000L + digits.toLong()
    }

    /** True for 10-digit North American keys. */
    fun isNanp(key: Long?) = key != null && key < 10_000_000_000L

    /** "(206) 555-0182" for North American numbers; anything else is returned as given. */
    fun pretty(raw: String): String {
        val k = key(raw)
        if (k == null || !isNanp(k)) return raw
        val s = k.toString().padStart(10, '0')
        return "(${s.substring(0, 3)}) ${s.substring(3, 6)}-${s.substring(6)}"
    }

    private val EMERGENCY = setOf("911", "112", "988")

    fun isEmergency(raw: String?): Boolean = raw?.filter { it.isDigit() } in EMERGENCY
}
