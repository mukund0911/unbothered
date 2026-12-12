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
    FTC_DEBT,
    FTC_REPEATED,
    REPEAT_CALLER,
    DELIVERY_DAY,
    RECOGNIZED_NAME,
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
    val deliveryDays: Boolean = true,
    val recognizedNamesRing: Boolean = true,
    val useFtc: Boolean = true,
)

/** Everything known about a call at the moment it arrives. */
data class CallFacts(
    val number: Long?,                    // null = private / withheld / short code
    val isContact: Boolean?,              // null = couldn't check (no permission)
    val carrierName: String? = null,
    val verification: Verification = Verification.UNSUPPORTED,
    val blockedByYou: Boolean = false,
    val trustedByYou: Boolean = false,
    val calledBefore: Boolean = false,
    val talkedBefore: Boolean = false,    // answered an earlier call and talked >= 30 s
    val repeatWithinMinutes: Boolean = false,
    val emergencyRecently: Boolean = false,
    val deliveryWindow: Boolean = false,
    val ftc: FtcHit? = null,
)

data class Decision(
    val action: Action,
    val reason: Reason,
    /** True when the call starts silently but should ring if Pixel shows a real name for it. */
    val upgradeOnName: Boolean = false,
)

/**
 * The rules, in order. The first that applies wins. Pure function: no Android, fully tested.
 *
 * Principle: decline only with good reason to distrust, ring with good reason to trust,
 * and let everything else ring silently (on screen, no sound) so nothing is lost.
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

        val ftc = if (s.useFtc) f.ftc else null
        if (ftc != null && ftc.debt) return Decision(Action.DECLINE, Reason.FTC_DEBT)
        if (ftc != null && ftc.reports >= 2) return Decision(Action.DECLINE, Reason.FTC_REPEATED)

        if (s.repeatRings && f.repeatWithinMinutes && f.number != null) return Decision(Action.RING, Reason.REPEAT_CALLER)
        if (s.deliveryDays && f.deliveryWindow && f.number != null) return Decision(Action.RING, Reason.DELIVERY_DAY)

        if (ftc != null) return Decision(Action.SILENT, Reason.FTC_ONCE)

        if (f.number == null) {
            return if (s.privateDecline) Decision(Action.DECLINE, Reason.PRIVATE_NUMBER)
            else Decision(Action.SILENT, Reason.PRIVATE_NUMBER)
        }

        if (s.recognizedNamesRing && CallerName.looksReal(f.carrierName)) {
            return Decision(Action.RING, Reason.RECOGNIZED_NAME)
        }

        return when (s.unknown) {
            UnknownMode.RING -> Decision(Action.RING, Reason.UNKNOWN)
            UnknownMode.DECLINE -> Decision(Action.DECLINE, Reason.UNKNOWN)
            UnknownMode.SILENT -> Decision(Action.SILENT, Reason.UNKNOWN, upgradeOnName = s.recognizedNamesRing)
        }
    }
}
