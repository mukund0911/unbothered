package app.unbothered

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/** The three things Android has to grant before Unbothered can do its job. */
data class Access(
    val screening: Boolean,
    val history: Boolean,       // contacts, call history, and hanging up spam
    val notifications: Boolean, // reading Pixel's caller names and delivery alerts
) {
    val missing: Int get() = listOf(screening, history, notifications).count { !it }
    val all: Boolean get() = missing == 0

    companion object {
        val HISTORY_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.ANSWER_PHONE_CALLS,
        )

        fun check(c: Context): Access {
            val rm = c.getSystemService(RoleManager::class.java)
            val role = rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
            val history = HISTORY_PERMISSIONS.all { c.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
            val listener = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners")
                .orEmpty().contains(c.packageName)
            return Access(role, history, listener)
        }
    }
}
