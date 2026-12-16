package app.unbothered.core

/** What happens to an incoming call. */
enum class Action { RING, SILENT, DECLINE }

/** Why. The UI turns these into words; the order here matches the order rules are checked. */
enum class Reason {
    SCREENING_OFF,
    EMERGENCY_WINDOW,
    CONTACT,
    BLOCKED_BY_YOU,
    FAKED_CALLER_ID,
    TRUSTED_BY_YOU,
    CALLED_BEFORE,
    TALKED_BEFORE,
    PIXEL_FLAGGED_BEFORE,
    FTC_DEBT,
    FTC_REPEATED,
    REPEAT_CALLER,
    EXPECTED_CALL,
    RECOGNIZED_NAME,
    PIXEL_SPAM,
    FTC_ONCE,
    PRIVATE_NUMBER,
    UNKNOWN,
}

enum class Verification { PASSED, FAILED, NOT_VERIFIED, UNSUPPORTED }

/** What the FTC complaint data says about a number in the last 30 days. */
data class FtcHit(val reports: Int, val debt: Boolean, val robocall: Boolean)

enum class UnknownMode { SILENT, DECLINE, RING }

data class Settings(
    val screening: Boolean = true,
    val unknown: UnknownMode = UnknownMode.SILENT,
    val privateDecline: Boolean = false,
    val repeatRings: Boolean = true,
    val expectedCalls: Boolean = true,
    val recognizedNamesRing: Boolean = true,
    val useFtc: Boolean = true,
    /** When Pixel's incoming-call screen labels a screened call as spam, hang it up. */
    val hangUpSpam: Boolean = true,
)

/** Reasons that mean you know this caller: Pixel's spam label never overrides these. */
val HARD_TRUST = setOf(
    Reason.EMERGENCY_WINDOW, Reason.CONTACT, Reason.TRUSTED_BY_YOU, Reason.CALLED_BEFORE, Reason.TALKED_BEFORE,
    Reason.SCREENING_OFF,
)

/** Everything known about a call at the moment it arrives. */
data class CallFacts(
    val number: Long?,                    // null = private / withheld
    val isContact: Boolean?,              // null = couldn't check (no permission)
    val carrierName: String? = null,
    val verification: Verification = Verification.UNSUPPORTED,
    val blockedByYou: Boolean = false,
    val trustedByYou: Boolean = false,
    val calledBefore: Boolean = false,    // an outgoing call to it connected for 10 s or more
    val talkedBefore: Boolean = false,    // answered an earlier call from it and talked 30 s or more
    val pixelFlaggedBefore: Boolean = false,
    val repeatWithinMinutes: Boolean = false,
    val emergencyRecently: Boolean = false,
    val expectedWindow: Boolean = false,  // a ride or delivery is in progress
    val ftc: FtcHit? = null,
    /** Can we read Pixel's incoming-call screen (notification access granted and connected)? */
    val canCheckPixel: Boolean = true,
)

/**
 * @param ringAfterCheck the call starts silently and rings a moment later, unless Pixel's
 *   incoming-call screen labels it as spam. Used for every "probably fine" stranger.
 * @param upgradeOnName the call stays silent, but rings if Pixel shows a real name for it.
 */
data class Decision(
    val action: Action,
    val reason: Reason,
    val ringAfterCheck: Boolean = false,
    val upgradeOnName: Boolean = false,
)

/**
 * The rules, in order. The first that applies wins. Pure function: no Android, fully tested.
 *
 * Three tiers:
 *  - Hard trust (contacts, people you've called or talked to, your own "Let it ring") rings at once.
 *  - Spam evidence (your block, faked caller ID, Pixel's spam label, FTC reports) declines.
 *  - Soft trust (second call, ride or delivery in progress, a real caller name) never rings on its
 *    own: the call starts silently and rings only once Pixel has had its say. So spam can't ride
 *    in on an Uber trip or a repeat dial.
 * Everyone else rings silently: on screen, no sound.
 */
object Rules {
    fun decide(f: CallFacts, s: Settings): Decision {
        if (!s.screening) return Decision(Action.RING, Reason.SCREENING_OFF)
        if (f.emergencyRecently) return Decision(Action.RING, Reason.EMERGENCY_WINDOW)
        // Can't read contacts: never block anyone.
        if (f.isContact == null || f.isContact) return Decision(Action.RING, Reason.CONTACT)

        if (f.blockedByYou) return Decision(Action.DECLINE, Reason.BLOCKED_BY_YOU)
        if (f.verification == Verification.FAILED) return Decision(Action.DECLINE, Reason.FAKED_CALLER_ID)

        if (f.trustedByYou) return Decision(Action.RING, Reason.TRUSTED_BY_YOU)
        if (f.calledBefore) return Decision(Action.RING, Reason.CALLED_BEFORE)
        if (f.talkedBefore) return Decision(Action.RING, Reason.TALKED_BEFORE)

        if (f.pixelFlaggedBefore) return Decision(Action.DECLINE, Reason.PIXEL_FLAGGED_BEFORE)
        val ftc = if (s.useFtc) f.ftc else null
        if (ftc != null && ftc.debt) return Decision(Action.DECLINE, Reason.FTC_DEBT)
        if (ftc != null && ftc.reports >= 2) return Decision(Action.DECLINE, Reason.FTC_REPEATED)

        fun soft(r: Reason) =
            if (f.canCheckPixel) Decision(Action.SILENT, r, ringAfterCheck = true) else Decision(Action.RING, r)

        if (f.number != null) {
            if (s.repeatRings && f.repeatWithinMinutes) return soft(Reason.REPEAT_CALLER)
            if (s.expectedCalls && f.expectedWindow) return soft(Reason.EXPECTED_CALL)
        }

        if (ftc != null) return Decision(Action.SILENT, Reason.FTC_ONCE)

        if (f.number == null) {
            return if (s.privateDecline) Decision(Action.DECLINE, Reason.PRIVATE_NUMBER)
            else Decision(Action.SILENT, Reason.PRIVATE_NUMBER)
        }

        if (s.recognizedNamesRing && CallerName.looksReal(f.carrierName)) return soft(Reason.RECOGNIZED_NAME)

        return when (s.unknown) {
            UnknownMode.RING -> soft(Reason.UNKNOWN)
            UnknownMode.DECLINE -> Decision(Action.DECLINE, Reason.UNKNOWN)
            UnknownMode.SILENT -> Decision(
                Action.SILENT, Reason.UNKNOWN,
                upgradeOnName = s.recognizedNamesRing && f.canCheckPixel,
            )
        }
    }
}
