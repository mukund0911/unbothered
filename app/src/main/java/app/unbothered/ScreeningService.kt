package app.unbothered

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService

/**
 * Runs for every incoming call. Callers saved in Contacts ring normally.
 * Everyone else is rejected (the carrier normally sends that to voicemail) or silenced.
 *
 * Fail-open: if anything goes wrong or contacts can't be read, the call rings through.
 */
class ScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val allow = CallResponse.Builder().build()
        try {
            if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING || !Store.isEnabled(this)) {
                respondToCall(callDetails, allow)
                return
            }

            val number = callDetails.handle?.schemeSpecificPart.orEmpty()

            // null means "couldn't check" (no contacts permission) -> never block.
            val known = if (number.isBlank()) false else isInContacts(this, number)
            if (known == null || known) {
                respondToCall(callDetails, allow)
                return
            }

            if (number.isNotBlank() && Store.allowRepeat(this) &&
                Store.recentlyRejected(this, number, REPEAT_WINDOW_MS)
            ) {
                Store.log(this, LogEntry(now(), LogEntry.CALL, number, "repeat caller", "ALLOWED"))
                respondToCall(callDetails, allow)
                return
            }

            val reject = Store.rejectMode(this)
            Store.log(
                this,
                LogEntry(now(), LogEntry.CALL, number.ifBlank { "Private number" }, "", if (reject) "REJECTED" else "SILENCED"),
            )
            val response = CallResponse.Builder()
                .setDisallowCall(reject)
                .setRejectCall(reject)
                .setSilenceCall(!reject)
                .setSkipNotification(true) // no "missed call" nag; the voicemail alert comes later
                .build()
            respondToCall(callDetails, response)
        } catch (e: Exception) {
            respondToCall(callDetails, allow)
        }
    }

    private fun now() = System.currentTimeMillis()

    companion object {
        private const val REPEAT_WINDOW_MS = 5 * 60 * 1000L

        /** true/false = answer from Contacts; null = permission missing, so we can't tell. */
        fun isInContacts(context: Context, number: String): Boolean? {
            if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                return null
            }
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            return try {
                context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                    ?.use { it.count > 0 } ?: false
            } catch (e: Exception) {
                null
            }
        }
    }
}
