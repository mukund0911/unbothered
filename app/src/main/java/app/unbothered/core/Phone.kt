package app.unbothered.core

/** Phone number helpers. Pure Kotlin so they can be unit tested. */
object Phone {
    /**
     * A comparable key for a North American number: its last 10 digits as a Long.
     * Null for short codes, private numbers and anything with fewer than 10 digits.
     */
    fun key(raw: String?): Long? {
        if (raw == null) return null
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 10) return null
        return digits.takeLast(10).toLongOrNull()
    }

    /** "(206) 555-0182" for 10-digit numbers; anything else is returned as given. */
    fun pretty(raw: String): String {
        val k = key(raw) ?: return raw
        val s = k.toString().padStart(10, '0')
        return "(${s.substring(0, 3)}) ${s.substring(3, 6)}-${s.substring(6)}"
    }

    private val EMERGENCY = setOf("911", "112", "988")

    fun isEmergency(raw: String?): Boolean = raw?.filter { it.isDigit() } in EMERGENCY
}
