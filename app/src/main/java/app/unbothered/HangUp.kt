package app.unbothered

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.telecom.TelecomManager

/**
 * Ends a ringing spam call.
 *
 * Android's endCall() ends the *foreground* call, which would be your current conversation if you
 * were on one. So it only runs when no call is in progress: the ringing spam call is then the
 * only call there is.
 */
object HangUp {
    enum class Result { DONE, NO_PERMISSION, ON_ANOTHER_CALL, FAILED }

    fun ringingCall(c: Context): Result {
        if (c.checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) {
            return Result.NO_PERMISSION
        }
        val audio = c.getSystemService(AudioManager::class.java)
        if (audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION) {
            return Result.ON_ANOTHER_CALL
        }
        return try {
            val telecom = c.getSystemService(TelecomManager::class.java)
            @Suppress("DEPRECATION")
            if (telecom.endCall()) Result.DONE else Result.FAILED
        } catch (e: SecurityException) {
            Result.NO_PERMISSION
        } catch (e: Exception) {
            Result.FAILED
        }
    }

    /** "ringing", "in a call" etc., for the call timeline. */
    fun audioState(c: Context): String = when (c.getSystemService(AudioManager::class.java).mode) {
        AudioManager.MODE_RINGTONE -> "phone ringing"
        AudioManager.MODE_IN_CALL -> "in a call"
        AudioManager.MODE_IN_COMMUNICATION -> "in a VoIP call"
        AudioManager.MODE_CALL_SCREENING -> "being screened"
        else -> "quiet"
    }
}
