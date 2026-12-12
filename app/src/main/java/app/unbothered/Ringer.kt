package app.unbothered

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat

/**
 * Rings a call that started silently, once Unbothered has decided it should ring.
 *
 * Behaves like the phone's own ringer: follows the ringer mode (silent, vibrate, sound) and
 * Do Not Disturb, never plays over a call you're already on (a short buzz instead, like call
 * waiting), stops when you answer, decline, or press the power button, and gives up after 40 s.
 */
object Ringer {
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var screenOff: BroadcastReceiver? = null
    private var appContext: Context? = null
    private val handler = Handler(Looper.getMainLooper())
    private val stopper = Runnable { stop() }

    /** @return true if it is now ringing or vibrating. */
    @Synchronized
    fun start(c: Context): Boolean {
        stop()
        val ctx = c.applicationContext
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return false
        val audio = ctx.getSystemService(AudioManager::class.java)
        val mode = audio.ringerMode
        if (mode == AudioManager.RINGER_MODE_SILENT) return false

        val vib = vibrator(ctx)
        if (audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION) {
            // Already on a call: a call-waiting style buzz, never a ringtone in your ear.
            vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 200, 200, 200), -1))
            return true
        }

        if (mode == AudioManager.RINGER_MODE_NORMAL) {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(ctx, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                isLooping = true
                play()
            }
        }
        vibrator = vib?.apply { vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 1100), 0)) }

        // The power button silences a ringing phone; do the same.
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = stop()
        }
        ContextCompat.registerReceiver(ctx, r, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
        screenOff = r
        appContext = ctx

        handler.postDelayed(stopper, 40_000)
        return ringtone != null || vibrator != null
    }

    @Synchronized
    fun stop() {
        handler.removeCallbacks(stopper)
        ringtone?.stop()
        ringtone = null
        vibrator?.cancel()
        vibrator = null
        screenOff?.let { r -> runCatching { appContext?.unregisterReceiver(r) } }
        screenOff = null
    }

    private fun vibrator(c: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) {
            c.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            c.getSystemService(Vibrator::class.java)
        }
}
