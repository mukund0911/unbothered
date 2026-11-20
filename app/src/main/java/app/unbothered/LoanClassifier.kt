package app.unbothered

/**
 * On-device keyword scorer for "pre-approved loan"-style spam. Pure Kotlin (no Android
 * dependencies) so it can be unit tested on a laptop.
 *
 * Phrases are matched on normalized text: lowercase, punctuation turned into spaces,
 * so "Pre-approved!" matches "pre approved".
 */
object LoanClassifier {

    data class Result(val isLoanOffer: Boolean, val score: Int, val matched: List<String>)

    // 3 points each: phrases that are almost only used in loan / debt solicitations.
    private val STRONG = listOf(
        "pre approved", "preapproved", "pre qualified", "prequalified",
        "personal loan", "business loan", "student loan", "payday loan", "loan offer",
        "loan options", "loan amount", "debt consolidation", "consolidate your debt",
        "consolidate your bills", "no credit check", "line of credit", "credit line",
        "working capital", "merchant cash", "cash advance", "lower your interest",
        "lower interest rate", "lower your rate", "low interest rate",
        "approved for up to", "qualify for up to", "qualify for a loan", "funding available",
    )

    // 2 points each.
    private val MEDIUM = listOf(
        "loan", "loans", "interest rate", "interest rates", "refinance", "debt relief", "consolidate",
    )

    // 1 point each.
    private val WEAK = listOf(
        "approved", "qualify", "eligible", "funding", "financing", "limited time",
        "credit", "mortgage", "lender", "apr", "debt",
    )

    // Topics that are almost always a real call. These raise the bar instead of blocking outright.
    private val SAFE = listOf(
        "interview", "recruiter", "recruiting", "appointment", "prescription", "pharmacy",
        "delivery", "your order", "your package", "doctor", "dentist", "school",
    )

    private const val THRESHOLD = 4
    private const val THRESHOLD_WITH_SAFE_CONTEXT = 7

    /** Built-in phrases, strongest first. Shown in the app, where each can be switched off. */
    val builtIn: List<String> = STRONG + MEDIUM + WEAK

    private fun regexFor(term: String) = Regex("\\b" + Regex.escape(term) + "\\b")

    private val strongRx = STRONG.map { it to regexFor(it) }
    private val mediumRx = MEDIUM.map { it to regexFor(it) }
    private val weakRx = WEAK.map { it to regexFor(it) }
    private val safeRx = SAFE.map { regexFor(it) }

    fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    /**
     * @param custom the user's own phrases. Any one of them is enough to filter a voicemail.
     * @param disabled built-in phrases the user switched off.
     */
    fun classify(
        rawText: String?,
        custom: Collection<String> = emptyList(),
        disabled: Set<String> = emptySet(),
    ): Result {
        if (rawText.isNullOrBlank()) return Result(false, 0, emptyList())
        val t = normalize(rawText)

        val matched = mutableListOf<String>()
        var score = 0
        for ((term, rx) in strongRx) if (term !in disabled && rx.containsMatchIn(t)) { score += 3; matched += term }
        for ((term, rx) in mediumRx) if (term !in disabled && rx.containsMatchIn(t)) { score += 2; matched += term }
        for ((term, rx) in weakRx) if (term !in disabled && rx.containsMatchIn(t)) { score += 1; matched += term }
        for (phrase in custom) {
            val n = normalize(phrase)
            if (n.isNotEmpty() && regexFor(n).containsMatchIn(t)) {
                score += THRESHOLD_WITH_SAFE_CONTEXT
                matched += phrase
            }
        }

        val safeContext = safeRx.any { it.containsMatchIn(t) }
        val bar = if (safeContext) THRESHOLD_WITH_SAFE_CONTEXT else THRESHOLD
        return Result(score >= bar, score, matched)
    }
}
