package app.unbothered

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.unbothered.core.Action
import app.unbothered.core.CallerName
import app.unbothered.core.ExpectedCalls
import app.unbothered.core.HARD_TRUST
import app.unbothered.core.Reason
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads notifications; it never changes or hides any.
 *
 * 1. Pixel's incoming-call screen, for a call Unbothered started silently:
 *    - a spam label ("Suspected spam", "Scam likely", "Potential spam"): hang up, and decline the
 *      number next time (unless it's someone you know);
 *    - a "probably fine" call (ride in progress, second call, real carrier name): ring it after a
 *      short pause, so Google's caller-ID lookup has time to add a spam label first;
 *    - an unknown caller that Pixel names ("Butterflyxm"): ring it, after the same pause.
 *    Pixel can fill the name in a moment after the call appears, so every update is re-read,
 *    and ringing stops if a spam label shows up late.
 * 2. Ride and delivery alerts, which open (or close) a window in which unknown callers may ring.
 */
class NotificationWatcher : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private var callKey: String? = null       // the incoming-call notification we're following
    private var callId: Long = 0L              // the screened call it belongs to
    private var ringing = false
    private var spamSeen = false
    private var ringScheduled: Runnable? = null
    private var lastName = ""

    override fun onListenerConnected() { connected = true }

    override fun onListenerDisconnected() {
        connected = false
        reset()
    }

    override fun onDestroy() {
        connected = false
        reset()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            if (sbn.packageName == packageName) return
            val n = sbn.notification ?: return
            if (isPhoneApp(sbn.packageName)) {
                if (n.category == Notification.CATEGORY_CALL) onIncomingCall(sbn, n)
                return
            }
            onOther(sbn, n)
        } catch (e: Exception) {
            // Never let a parsing problem affect calls.
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.key == callKey) {
            if (callId != 0L) Store.event(this, callId, "Call ended")
            reset()
        }
    }

    private fun isPhoneApp(pkg: String) =
        pkg.contains("dialer", true) || pkg.contains("telecom", true) || pkg.endsWith(".phone") ||
            pkg.contains("incallui", true)

    private fun onIncomingCall(sbn: StatusBarNotification, n: Notification) {
        val e = n.extras
        // Answered: the notification switches to a running timer.
        if (e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)) {
            if (sbn.key == callKey) {
                if (callId != 0L) Store.event(this, callId, "Answered")
                reset()
            }
            return
        }
        val pending = Pending.get() ?: return
        if (callKey != sbn.key || callId != pending.id) {
            reset()
            callKey = sbn.key
            callId = pending.id
        }

        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val sub = e.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val raw = listOf(title, text, sub).filter { it.isNotEmpty() }.joinToString(" | ")
        val name = if (title.isNotEmpty() && !title.contains("incoming", true)) title else text

        // If the screen shows a number, it must be the screened call's number.
        val shown = Regex("[+\\d][\\d\\s().-]{6,}\\d").find(raw)?.value?.let { app.unbothered.core.Phone.key(it) }
        if (shown != null && pending.number != null && shown != pending.number) return

        val record = Store.calls(this).firstOrNull { it.id == pending.id } ?: return
        if (record.pixelRaw != raw) {
            Store.update(this, pending.id) { it.copy(pixelName = name, pixelRaw = raw) }
            Store.event(this, pending.id, "Pixel shows \"$raw\" · ${HangUp.audioState(this)}")
        }
        lastName = name

        if (CallerName.isSpamLabel(raw)) {
            if (!spamSeen) {
                spamSeen = true
                onSpamLabel(record)
            }
            return
        }
        if (spamSeen || ringing || ringScheduled != null) return

        when {
            // Give Google's caller-ID lookup a moment to add a spam label before ringing.
            pending.ringAfterCheck -> scheduleRing(pending.id, null) { true }
            pending.upgradeOnName && CallerName.looksReal(name) ->
                scheduleRing(pending.id, Reason.RECOGNIZED_NAME) { CallerName.looksReal(lastName) }
        }
    }

    private fun onSpamLabel(record: CallRecord) {
        cancelScheduledRing()
        if (ringing) {
            Ringer.stop()
            ringing = false
            Store.event(this, record.id, "Stopped ringing: Pixel labeled it spam")
        }
        if (record.reason in HARD_TRUST) {
            Store.event(this, record.id, "Pixel labeled it spam, but you know this number, so it was left alone")
            return
        }
        app.unbothered.core.Phone.key(record.number)?.let { Store.flag(this, it) }
        Store.update(this, record.id) { it.copy(action = Action.SILENT, reason = Reason.PIXEL_SPAM) }

        if (!Store.settings(this).hangUpSpam) return
        when (HangUp.ringingCall(this)) {
            HangUp.Result.DONE -> {
                Store.update(this, record.id) { it.copy(action = Action.DECLINE, hungUp = true) }
                Store.event(this, record.id, "Hung up")
            }
            HangUp.Result.NO_PERMISSION -> Store.event(this, record.id, "Couldn't hang up: allow \"phone calls\" in setup")
            HangUp.Result.ON_ANOTHER_CALL -> Store.event(this, record.id, "Didn't hang up: you were on another call")
            HangUp.Result.FAILED -> Store.event(this, record.id, "Hang-up failed")
        }
    }

    private fun scheduleRing(id: Long, reason: Reason?, stillOk: () -> Boolean) {
        val r = Runnable {
            ringScheduled = null
            if (spamSeen || callId != id || !stillOk()) return@Runnable
            val started = Ringer.start(this)
            ringing = started
            Store.update(this, id) { it.copy(action = Action.RING, reason = reason ?: it.reason) }
            Store.event(this, id, if (started) "Rang (no spam label after ${CHECK_DELAY_MS / 1000.0}s)" else "Would ring, but the phone is on silent or Do Not Disturb")
        }
        ringScheduled = r
        handler.postDelayed(r, CHECK_DELAY_MS)
    }

    private fun cancelScheduledRing() {
        ringScheduled?.let { handler.removeCallbacks(it) }
        ringScheduled = null
    }

    private fun reset() {
        cancelScheduledRing()
        if (ringing) Ringer.stop()
        ringing = false
        spamSeen = false
        callKey = null
        callId = 0L
        lastName = ""
    }

    private fun onOther(sbn: StatusBarNotification, n: Notification) {
        if (!Store.settings(this).expectedCalls) return
        val e = n.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = listOfNotNull(
            e.getCharSequence(Notification.EXTRA_TITLE),
            e.getCharSequence(Notification.EXTRA_TEXT),
            e.getCharSequence(Notification.EXTRA_BIG_TEXT),
        ).joinToString(" ")
        val signal = ExpectedCalls.classify(text)
        if (signal == ExpectedCalls.Signal.NONE) return

        val app = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (ex: Exception) {
            sbn.packageName
        }
        val why = "$app: ${title.ifBlank { text }.take(60)}"
        when (signal) {
            ExpectedCalls.Signal.UNTIL_MIDNIGHT -> {
                val zone = ZoneId.systemDefault()
                val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                Store.openDeliveryWindow(this, midnight, why)
            }
            ExpectedCalls.Signal.FOR_AN_HOUR -> Store.openDeliveryWindow(this, System.currentTimeMillis() + HOUR, why)
            ExpectedCalls.Signal.CLOSE -> {
                // A finished ride or meal ends its own window, but not a package expected later today.
                if (Store.deliveryUntil(this) - System.currentTimeMillis() <= HOUR + 60_000) Store.closeDeliveryWindow(this)
            }
            ExpectedCalls.Signal.NONE -> Unit
        }
    }

    companion object {
        private const val HOUR = 60 * 60 * 1000L
        private const val CHECK_DELAY_MS = 1_500L

        /** Whether Android has this listener running right now. */
        @Volatile var connected = false
            private set

        /** Whether notification access is granted (the listener will run). */
        fun granted(c: android.content.Context): Boolean =
            android.provider.Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners")
                .orEmpty().contains(c.packageName)
    }
}
