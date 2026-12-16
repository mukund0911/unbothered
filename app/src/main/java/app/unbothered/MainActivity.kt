package app.unbothered

import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.unbothered.core.Phone
import app.unbothered.ui.ActivityScreen
import app.unbothered.ui.C
import app.unbothered.ui.CallScreen
import app.unbothered.ui.HomeScreen
import app.unbothered.ui.Ic
import app.unbothered.ui.SettingsScreen
import app.unbothered.ui.SetupScreen
import app.unbothered.ui.UnbotheredTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always light, so keep the status and navigation bar icons dark.
        val transparent = Color.Transparent.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(transparent, transparent),
            navigationBarStyle = SystemBarStyle.light(transparent, transparent),
        )
        FtcList.schedule(this)
        setContent { UnbotheredTheme { App() } }
    }
}

private enum class Tab { Home, Activity, Settings }

@Composable
private fun App() {
    val ctx = LocalContext.current

    // Re-read everything when we come back to the app or when a service writes to the store.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    DisposableEffect(Unit) {
        val l = Store.listen(ctx) { tick++ }
        onDispose { Store.unlisten(ctx, l) }
    }

    val access = remember(tick) { Access.check(ctx) }
    val calls = remember(tick) { Store.calls(ctx) }
    val outcomes = remember(tick) { History.outcomes(ctx, calls.take(150)) }
    val week = remember(tick) { Store.week(ctx) }
    val settings = remember(tick) { Store.settings(ctx) }
    val ftc = remember(tick) { FtcList.status(ctx) }
    val deliveryUntil = remember(tick) { Store.deliveryUntil(ctx) }
    val deliveryWhy = remember(tick) { Store.deliveryWhy(ctx) }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }

    fun requestScreening() {
        val rm = ctx.getSystemService(RoleManager::class.java) ?: return
        roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
    }

    fun requestHistory() = permLauncher.launch(Access.HISTORY_PERMISSIONS)
    fun openListenerSettings() = ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    fun openAppInfo() = ctx.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)),
    )

    var showSetup by rememberSaveable { mutableStateOf(false) }
    var openCall by rememberSaveable { mutableLongStateOf(0L) }
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }

    if (showSetup || !Store.onboarded(ctx)) {
        BackHandler(enabled = showSetup) { showSetup = false }
        SetupScreen(
            access = access,
            onScreening = ::requestScreening,
            onHistory = ::requestHistory,
            onNotifications = ::openListenerSettings,
            onAppInfo = ::openAppInfo,
            onContinue = {
                Store.setOnboarded(ctx, true)
                showSetup = false
                tick++
            },
        )
        return
    }

    val record = calls.firstOrNull { it.id == openCall }
    if (openCall != 0L && record != null) {
        BackHandler { openCall = 0L }
        val key = Phone.key(record.number)
        CallScreen(
            r = record,
            outcome = outcomes[record.id],
            trusted = remember(tick) { Store.isTrusted(ctx, key) },
            blocked = remember(tick) { Store.isBlocked(ctx, key) },
            onTrust = { key?.let { Store.trust(ctx, it) } },
            onBlock = { key?.let { Store.block(ctx, it) } },
            onForget = { key?.let { Store.forget(ctx, it) } },
            onBack = { openCall = 0L },
        )
        return
    }

    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }
    Scaffold(
        containerColor = C.Surface,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                NavItem(Tab.Home, tab, "Home", Ic.Home) { tab = it }
                NavItem(Tab.Activity, tab, "Activity", Ic.List) { tab = it }
                NavItem(Tab.Settings, tab, "Settings", Ic.Settings) { tab = it }
            }
        },
    ) { padding ->
        when (tab) {
            Tab.Home -> HomeScreen(
                padding = padding,
                access = access,
                screeningOn = settings.screening,
                week = week,
                deliveryUntil = deliveryUntil,
                deliveryWhy = deliveryWhy,
                recent = calls.take(5),
                outcomes = outcomes,
                onFinishSetup = { showSetup = true },
                onEndDelivery = { Store.closeDeliveryWindow(ctx) },
                onOpen = { openCall = it.id },
                onSeeAll = { tab = Tab.Activity },
            )
            Tab.Activity -> ActivityScreen(
                padding = padding,
                calls = calls,
                outcomes = outcomes,
                onOpen = { openCall = it.id },
                onClear = { Store.clearCalls(ctx) },
            )
            Tab.Settings -> SettingsScreen(
                padding = padding,
                s = settings,
                access = access,
                ftc = ftc,
                onScreening = { Store.setScreening(ctx, it) },
                onUnknown = { Store.setUnknown(ctx, it) },
                onPrivateDecline = { Store.setPrivateDecline(ctx, it) },
                onRepeat = { Store.setRepeat(ctx, it) },
                onExpected = { Store.setExpectedCalls(ctx, it) },
                onNames = { Store.setRecognizedNames(ctx, it) },
                onFtc = { Store.setUseFtc(ctx, it) },
                onFtcUpdate = { FtcList.updateNow(ctx) },
                onHangUp = { Store.setHangUpSpam(ctx, it) },
                onSetup = { showSetup = true },
            )
        }
    }
}

@Composable
private fun RowScope.NavItem(me: Tab, current: Tab, label: String, icon: ImageVector, onSelect: (Tab) -> Unit) {
    NavigationBarItem(
        selected = me == current,
        onClick = { onSelect(me) },
        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
        label = { Text(label) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = C.SkyDeep,
            selectedTextColor = C.SkyDeep,
            indicatorColor = C.SkySoft,
            unselectedIconColor = C.Faint,
            unselectedTextColor = C.Faint,
        ),
    )
}
