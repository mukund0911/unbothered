package app.unbothered

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Watches for the phone app's "new voicemail" notification, reads the transcript text out of
 * it, and decides:
 *  - looks like a loan offer -> hide the notification (the voicemail itself stays in your dialer)
 *  - anything else          -> replace it with our own alert that carries the transcript preview
 *
 * Fail-open: no transcript, or notifications blocked for this app -> the original is left alone.
 */
class VoicemailListenerService : NotificationListenerService() {

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Voicemails worth hearing", NotificationManager.IMPORTANCE_HIGH),
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            handle(sbn)
        } catch (e: Exception) {
            // Never break the user's normal voicemail alerts because of a bug here.
        }
    }

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || !Store.isEnabled(this) || !Store.filterVoicemail(this)) return
        val n = sbn.notification ?: return
        if (!looksLikeVoicemail(sbn.packageName, n)) return

        val nm = getSystemService(NotificationManager::class.java)
        // If we can't post our own alert, don't hide theirs.
        if (!nm.areNotificationsEnabled()) return

        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
        ).joinToString(" ") + " " + (extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString(" ") ?: "")
        val transcript = body.trim()

        val result = LoanClassifier.classify(
            "$title $transcript",
            custom = Store.customPhrases(this),
            disabled = Store.disabledPhrases(this),
        )
        val ourId = sbn.key.hashCode()

        if (result.isLoanOffer) {
            cancelNotification(sbn.key)
            nm.cancel(ourId)
            Store.log(this, LogEntry(System.currentTimeMillis(), LogEntry.VOICEMAIL, title, transcript, "FILTERED"))
            return
        }

        // Real (or unknown) voicemail: swap their alert for ours, keeping the tap-to-open action.
        val text = transcript.ifBlank { "No transcript available" }
        val ours = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_unbothered)
            .setColor(0xFF6CB6FF.toInt())
            .setContentTitle(title.ifBlank { "New voicemail" })
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(n.contentIntent)
            .setAutoCancel(true)
            .build()
        nm.notify(ourId, ours)
        cancelNotification(sbn.key)
        Store.log(this, LogEntry(System.currentTimeMillis(), LogEntry.VOICEMAIL, title, transcript, "DELIVERED"))
    }

    private fun looksLikeVoicemail(pkg: String, n: Notification): Boolean {
        val phoneApp = PHONE_PACKAGE_HINTS.any { pkg.contains(it, ignoreCase = true) }
        if (!phoneApp) return false
        val extras = n.extras
        val haystack = listOfNotNull(
            n.channelId,
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TEXT),
        ).joinToString(" ").lowercase()
        return "voicemail" in haystack || "voice mail" in haystack
    }

    companion object {
        private const val CHANNEL_ID = "real_voicemails"

        // Google Phone, Samsung Phone, carrier visual-voicemail apps, and stock Android dialers.
        private val PHONE_PACKAGE_HINTS = listOf("dialer", "phone", "vvm", "voicemail", "telecom")
    }
}
