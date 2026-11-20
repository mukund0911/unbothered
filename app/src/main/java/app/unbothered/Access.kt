package app.unbothered

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/** The four things Android has to grant before Unbothered can do its job. */
data class Access(
    val screening: Boolean,
    val contacts: Boolean,
    val voicemailAlerts: Boolean,
    val notifications: Boolean,
) {
    val missing: Int get() = listOf(screening, contacts, voicemailAlerts, notifications).count { !it }
    val all: Boolean get() = missing == 0

    companion object {
        fun check(c: Context): Access {
            val rm = c.getSystemService(RoleManager::class.java)
            val role = rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
            val contacts = c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            val listener = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners")
                .orEmpty().contains(c.packageName)
            val notify = Build.VERSION.SDK_INT < 33 ||
                c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            return Access(role, contacts, listener, notify)
        }
    }
}
