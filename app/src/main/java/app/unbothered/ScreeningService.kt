package app.unbothered

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.Connection
import android.telecom.TelecomManager
import app.unbothered.core.Action
import app.unbothered.core.CallFacts
import app.unbothered.core.Phone
import app.unbothered.core.Rules
import app.unbothered.core.Verification
import java.util.concurrent.Executors

/**
 * Runs for every incoming call, before it rings. Gathers what the phone knows about the caller,
 * applies [Rules], and answers: ring, ring silently, or decline.
 *
 * Fail-open: any error rings the call normally.
 */
class ScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }
        // Contacts and call-history queries stay off the main thread.
        worker.execute {
            val response = try {
                screen(callDetails)
            } catch (e: Exception) {
                CallResponse.Builder().build()
            }
            respondToCall(callDetails, response)
        }
    }

    private fun screen(d: Call.Details): CallResponse {
        val now = System.currentTimeMillis()
        val settings = Store.settings(this)
        val raw = d.handle?.schemeSpecificPart.orEmpty()
        val presented = d.handlePresentation == TelecomManager.PRESENTATION_ALLOWED && raw.isNotBlank()
        val number = if (presented) Phone.key(raw) else null

        val carrierName = if (d.callerDisplayNamePresentation == TelecomManager.PRESENTATION_ALLOWED) {
            d.callerDisplayName.orEmpty().trim()
        } else ""

        val verification = if (Build.VERSION.SDK_INT >= 30) {
            when (d.callerNumberVerificationStatus) {
                Connection.VERIFICATION_STATUS_PASSED -> Verification.PASSED
                Connection.VERIFICATION_STATUS_FAILED -> Verification.FAILED
                else -> Verification.NOT_VERIFIED
            }
        } else Verification.UNSUPPORTED

        val isContact = if (presented) History.isContact(this, raw) else false
        val history = History.facts(this, number)
        val ftc = FtcList.lookup(this, number)

        val facts = CallFacts(
            number = number,
            isContact = isContact,
            carrierName = carrierName,
            verification = verification,
            blockedByYou = Store.isBlocked(this, number),
            trustedByYou = Store.isTrusted(this, number),
            calledBefore = history.calledBefore,
            talkedBefore = history.talkedBefore,
            repeatWithinMinutes = Store.screenedRecently(this, number, REPEAT_WINDOW_MS),
            emergencyRecently = history.emergencyRecently,
            deliveryWindow = Store.deliveryActive(this),
            ftc = ftc,
        )
        val decision = Rules.decide(facts, settings)

        // Contacts aren't logged: Activity is about strangers.
        if (decision.reason != app.unbothered.core.Reason.CONTACT &&
            decision.reason != app.unbothered.core.Reason.SCREENING_OFF
        ) {
            Store.record(
                this,
                CallRecord(
                    id = now,
                    number = if (presented) raw else "",
                    action = decision.action,
                    reason = decision.reason,
                    carrierName = carrierName,
                    verification = verification.name,
                    ftcReports = ftc?.reports ?: 0,
                    ftcDebt = ftc?.debt ?: false,
                ),
            )
            // The notification watcher fills in the name Pixel shows and may ring the call.
            Pending.set(Pending.Call(id = now, number = number, upgradeOnName = decision.upgradeOnName))
        }

        return when (decision.action) {
            Action.RING -> CallResponse.Builder().build()
            Action.SILENT -> CallResponse.Builder().setSilenceCall(true).build()
            Action.DECLINE -> CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipNotification(true)
                .build()
        }
    }

    companion object {
        private const val REPEAT_WINDOW_MS = 5 * 60 * 1000L
        private val worker = Executors.newSingleThreadExecutor()
    }
}

/** The call currently being screened, shared with [NotificationWatcher] (same process). */
object Pending {
    data class Call(val id: Long, val number: Long?, val upgradeOnName: Boolean)

    @Volatile private var current: Call? = null

    fun set(c: Call) { current = c }

    /** The pending call if it arrived within the last 30 seconds. */
    fun get(): Call? = current?.takeIf { System.currentTimeMillis() - it.id < 30_000 }

    fun clear() { current = null }
}
