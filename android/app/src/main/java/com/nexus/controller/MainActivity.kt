package com.nexus.controller

import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.nexus.controller.calibration.CalibrationScreen
import com.nexus.controller.controller.*
import com.nexus.controller.haptics.HapticControlEvent
import com.nexus.controller.haptics.HapticsSettingsScreen
import com.nexus.controller.haptics.NexusHapticEngine
import com.nexus.controller.networking.BluetoothTransportClient
import com.nexus.controller.networking.ConnectionScreen
import com.nexus.controller.networking.NexusWebSocketClient
import com.nexus.controller.profiles.DefaultProfiles
import com.nexus.controller.profiles.ProfilesScreen
import com.nexus.controller.settings.AppSettings
import com.nexus.controller.settings.SettingsScreen
import com.nexus.controller.settings.VerticalSettingsHubScreen
import com.nexus.controller.themes.NexusThemeId
import com.nexus.controller.themes.NexusThemes
import com.nexus.controller.themes.ThemeSelectorScreen

class MainActivity : ComponentActivity() {
    private lateinit var hapticEngine: NexusHapticEngine
    private lateinit var wsClient: NexusWebSocketClient
    private lateinit var btClient: BluetoothTransportClient
    @Volatile private var isGamepadImmersive: Boolean = true

    private fun applySystemBars(immersive: Boolean) {
        isGamepadImmersive = immersive
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && isGamepadImmersive) {
            applySystemBars(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        hapticEngine = NexusHapticEngine(this)
        btClient = BluetoothTransportClient(this, lifecycleScope)

        var allProfiles by mutableStateOf(DefaultProfiles.all())
        var currentProfile by mutableStateOf(allProfiles.first())
        var currentStyle by mutableStateOf(ControllerStyle.ELITE_3D)
        var appSettings by mutableStateOf(AppSettings(themeId = NexusThemeId.ROBOT_WHITE))

        wsClient = NexusWebSocketClient(
            scope = lifecycleScope,
            onConnectedHaptic = { hapticEngine.trigger(HapticControlEvent.CONNECTED, currentProfile.haptics) },
            onDisconnectedHaptic = { hapticEngine.trigger(HapticControlEvent.DISCONNECTED, currentProfile.haptics) }
        )

        setContent {
            val palette = NexusThemes.getPalette(appSettings.themeId, appSettings.customAccentArgb)
            val telemetry by wsClient.telemetry.collectAsState()
            val btConnected by btClient.connected.collectAsState()
            val btStatus by btClient.status.collectAsState()
            var screen by remember { mutableStateOf("gamepad") }
            val (batteryPct, charging) = remember { readBatteryStatus() }
            var btDevices by remember { mutableStateOf(btClient.getPairedDevices()) }

            // Switch seamlessly between Landscape Fullscreen (Gamepad) and Portrait Vertical (Settings)
            LaunchedEffect(screen) {
                val gamingMode = (screen == "gamepad" || screen == "edit_drag")
                requestedOrientation = if (gamingMode) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
                applySystemBars(immersive = gamingMode)
            }

            if (screen == "gamepad" || screen == "edit_drag") {
                GamepadScreen(
                    profile = currentProfile,
                    style = currentStyle,
                    palette = palette,
                    telemetry = telemetry,
                    btConnected = btConnected,
                    batteryPercent = batteryPct,
                    hapticEngine = hapticEngine,
                    editLayoutMode = (screen == "edit_drag"),
                    onUpdateLayout = { currentProfile = currentProfile.copy(landscapeLayout = it) },
                    onExitEditLayout = { screen = "gamepad" },
                    onStateChanged = { state ->
                        if (screen == "gamepad") {
                            if (btConnected) btClient.sendGamepadState(state)
                            wsClient.sendGamepadState(state)
                        }
                    },
                    onOpenSettings = { screen = "hub" }
                )
            } else {
                // Safe inset-padded vertical portrait container for all Settings & Pairing screens
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    when (screen) {
                        "hub" -> VerticalSettingsHubScreen(
                            connectionSummary = if (btConnected) btStatus else "${telemetry.status} — ${telemetry.message}",
                            palette = palette,
                            onNavigate = { screen = it },
                            onBack = { screen = "gamepad" }
                        )
                        "connect" -> ConnectionScreen(
                            telemetry = telemetry,
                            btStatus = btStatus,
                            btDevices = btDevices,
                            onRefreshBtDevices = { btDevices = btClient.getPairedDevices() },
                            palette = palette,
                            onConnectWifi = { wsClient.connect(it, batteryPct, charging, appSettings.autoReconnect) },
                            onDisconnectWifi = { wsClient.sendNeutralAndDisconnect() },
                            onConnectBt = { btClient.connect(it) },
                            onDisconnectBt = { btClient.disconnect() },
                            onBack = { screen = "hub" }
                        )
                        "layout" -> LayoutEditorScreen(
                            currentStyle = currentStyle,
                            layout = currentProfile.landscapeLayout,
                            palette = palette,
                            onSelectStyle = { currentStyle = it },
                            onUpdate = { currentProfile = currentProfile.copy(landscapeLayout = it) },
                            onBack = { screen = "hub" }
                        )
                        "mapping" -> ButtonMappingScreen(
                            mapping = currentProfile.mapping,
                            palette = palette,
                            onUpdate = { currentProfile = currentProfile.copy(mapping = it) },
                            onBack = { screen = "hub" }
                        )
                        "calibration" -> CalibrationScreen(
                            leftStick = currentProfile.leftStick,
                            rightStick = currentProfile.rightStick,
                            palette = palette,
                            onSave = { l, r -> currentProfile = currentProfile.copy(leftStick = l, rightStick = r) },
                            onBack = { screen = "hub" }
                        )
                        "haptics" -> HapticsSettingsScreen(
                            config = currentProfile.haptics,
                            engine = hapticEngine,
                            palette = palette,
                            onUpdate = { currentProfile = currentProfile.copy(haptics = it) },
                            onBack = { screen = "hub" }
                        )
                        "profiles" -> ProfilesScreen(
                            profiles = allProfiles,
                            activeId = currentProfile.id,
                            palette = palette,
                            onSelect = { currentProfile = it; screen = "gamepad" },
                            onDuplicate = { src ->
                                val copy = src.copy(id = "custom_${System.currentTimeMillis()}", name = "${src.name} Copy")
                                allProfiles = allProfiles + copy
                            },
                            onBack = { screen = "hub" }
                        )
                        "settings" -> SettingsScreen(
                            settings = appSettings,
                            palette = palette,
                            onUpdate = { appSettings = it },
                            onBack = { screen = "hub" }
                        )
                        "themes" -> ThemeSelectorScreen(
                            currentTheme = appSettings.themeId,
                            customAccentArgb = appSettings.customAccentArgb,
                            palette = palette,
                            onSelectTheme = { t, argb -> appSettings = appSettings.copy(themeId = t, customAccentArgb = argb) },
                            onBack = { screen = "hub" }
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (::wsClient.isInitialized) wsClient.sendGamepadState(GamepadState.NEUTRAL)
        if (::btClient.isInitialized) btClient.sendGamepadState(GamepadState.NEUTRAL)
    }

    override fun onDestroy() {
        if (::wsClient.isInitialized) wsClient.sendNeutralAndDisconnect()
        if (::btClient.isInitialized) btClient.disconnect()
        super.onDestroy()
    }

    private fun readBatteryStatus(): Pair<Int, Boolean> {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return ((level * 100) / scale.coerceAtLeast(1)) to charging
    }
}
