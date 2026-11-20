package app.unbothered

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.unbothered.ui.ActivityScreen
import app.unbothered.ui.C
import app.unbothered.ui.HomeScreen
import app.unbothered.ui.Ic
import app.unbothered.ui.PhrasesScreen
import app.unbothered.ui.SettingsScreen
import app.unbothered.ui.SettingsState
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
    val entries = remember(tick) { Store.entries(ctx) }
    val week = remember(tick) { Store.week(ctx) }
    val custom = remember(tick) { Store.customPhrases(ctx) }
    val disabled = remember(tick) { Store.disabledPhrases(ctx) }
    val settings = remember(tick) {
        SettingsState(
            screening = Store.isEnabled(ctx),
            reject = Store.rejectMode(ctx),
            repeat = Store.allowRepeat(ctx),
            filterVoicemail = Store.filterVoicemail(ctx),
            activePhrases = custom.toList() + LoanClassifier.builtIn.filter { it !in disabled },
        )
    }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }

    fun requestScreening() {
        val rm = ctx.getSystemService(RoleManager::class.java) ?: return
        roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
    }

    fun requestPermissions() {
        val perms = buildList {
            add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permLauncher.launch(perms.toTypedArray())
    }

    fun openListenerSettings() = ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    fun openAppInfo() = ctx.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)),
    )

    var showSetup by rememberSaveable { mutableStateOf(false) }
    var showPhrases by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }

    if (showSetup || !Store.onboarded(ctx)) {
        BackHandler(enabled = showSetup) { showSetup = false }
        SetupScreen(
            access = access,
            onScreening = ::requestScreening,
            onPermissions = ::requestPermissions,
            onVoicemailAlerts = ::openListenerSettings,
            onAppInfo = ::openAppInfo,
            onContinue = {
                Store.setOnboarded(ctx, true)
                showSetup = false
                tick++
            },
        )
        return
    }

    if (showPhrases) {
        BackHandler { showPhrases = false }
        PhrasesScreen(
            custom = custom,
            builtIn = LoanClassifier.builtIn,
            disabled = disabled,
            onAdd = { Store.addPhrase(ctx, it) },
            onRemove = { Store.removePhrase(ctx, it) },
            onToggle = { Store.toggleBuiltIn(ctx, it) },
            onBack = { showPhrases = false },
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
                recent = entries.take(5),
                onFinishSetup = { showSetup = true },
                onSeeAll = { tab = Tab.Activity },
            )
            Tab.Activity -> ActivityScreen(padding, entries, onClear = { Store.clearLog(ctx) })
            Tab.Settings -> SettingsScreen(
                padding = padding,
                s = settings,
                access = access,
                onScreening = { Store.setEnabled(ctx, it) },
                onReject = { Store.setRejectMode(ctx, it) },
                onRepeat = { Store.setAllowRepeat(ctx, it) },
                onFilterVoicemail = { Store.setFilterVoicemail(ctx, it) },
                onPhrases = { showPhrases = true },
                onSetup = { showSetup = true },
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(
    me: Tab, current: Tab, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onSelect: (Tab) -> Unit,
) {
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
