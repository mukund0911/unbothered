package app.unbothered

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.unbothered.core.Action
import app.unbothered.core.CallerName
import app.unbothered.core.Reason
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads two kinds of notifications (it never changes or hides any):
 *  1. Pixel's incoming-call notification, to learn the name Pixel recognized for a screened
 *     call. If the call started silently and the name looks real, it rings the call.
 *  2. Delivery alerts ("Out for delivery", "Your driver is on the way"), which open a window
 *     in which unknown callers ring normally.
 */
class NotificationWatcher : NotificationListenerService() {

    private var ringingKey: String? = null

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            if (sbn.packageName == packageName) return
            val n = sbn.notification ?: return
            if (isIncomingCall(sbn, n)) onIncomingCall(sbn, n) else onOther(sbn, n)
        } catch (e: Exception) {
            // Never let a parsing problem affect calls.
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.key == ringingKey) stopRinging()
    }

    override fun onListenerDisconnected() {
        stopRinging()
    }

    private fun isIncomingCall(sbn: StatusBarNotification, n: Notification): Boolean {
        val pkg = sbn.packageName
        val phoneApp = pkg.contains("dialer", true) || pkg.contains("telecom", true) || pkg.endsWith(".phone")
        return phoneApp && n.category == Notification.CATEGORY_CALL
    }

    private fun onIncomingCall(sbn: StatusBarNotification, n: Notification) {
        val extras = n.extras
        // Once the call is answered the notification switches to a running timer.
        val answered = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        if (answered) {
            if (sbn.key == ringingKey) stopRinging()
            return
        }
        val pending = Pending.get() ?: return
        val t = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val x = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        // Pixel puts the caller in the title and "Incoming call" in the text; allow for the reverse.
        val title = if (t.isNotEmpty() && !t.contains("incoming", true)) t else x
        if (title.isEmpty()) return
        val raw = listOf(t, x).filter { it.isNotEmpty() }.joinToString(" | ")

        val existing = Store.calls(this).firstOrNull { it.id == pending.id } ?: return
        if (existing.pixelRaw != raw) Store.update(this, pending.id) { it.copy(pixelName = title, pixelRaw = raw) }

        if (pending.upgradeOnName && ringingKey == null && CallerName.looksReal(title)) {
            Store.update(this, pending.id) { it.copy(action = Action.RING, reason = Reason.RECOGNIZED_NAME) }
            ringingKey = sbn.key
            Ringer.start(this)
        }
    }

    private fun stopRinging() {
        ringingKey = null
        Ringer.stop()
        Pending.clear()
    }

    private fun onOther(sbn: StatusBarNotification, n: Notification) {
        if (!Store.settings(this).deliveryDays) return
        val e = n.extras
        val text = listOfNotNull(
            e.getCharSequence(Notification.EXTRA_TITLE),
            e.getCharSequence(Notification.EXTRA_TEXT),
            e.getCharSequence(Notification.EXTRA_BIG_TEXT),
        ).joinToString(" ").lowercase()
        if (text.isBlank()) return

        val app = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (ex: Exception) {
            sbn.packageName
        }
        val now = System.currentTimeMillis()
        when {
            ALL_DAY.any { it in text } -> {
                val zone = ZoneId.systemDefault()
                val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                Store.openDeliveryWindow(this, midnight, "$app: ${firstLine(e)}")
            }
            SOON.any { it in text } -> Store.openDeliveryWindow(this, now + HOUR, "$app: ${firstLine(e)}")
        }
    }

    private fun firstLine(e: android.os.Bundle): String =
        (e.getCharSequence(Notification.EXTRA_TITLE) ?: e.getCharSequence(Notification.EXTRA_TEXT) ?: "")
            .toString().take(60)

    companion object {
        private const val HOUR = 60 * 60 * 1000L

        // Rings until midnight.
        private val ALL_DAY = listOf(
            "out for delivery", "arriving today", "arrives today", "delivery today", "will be delivered today",
            "scheduled for delivery today", "expected today",
        )

        // Rings for the next hour.
        private val SOON = listOf(
            "arriving soon", "arriving in", "on the way", "on its way", "is nearby", "is near",
            "driver is", "your dasher", "your shopper", "your courier", "courier is", "is approaching",
            "about to arrive", "almost there", "will call you", "is calling you", "picked up your order",
        )
    }
}
