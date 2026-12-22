package com.aura.foldmusic

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.aura.foldmusic.rendering.InAppEdgeLightOverlay
import com.aura.foldmusic.ui.screens.AuraSettingsHubView
import com.aura.foldmusic.ui.screens.CoverScreenDecksView
import com.aura.foldmusic.ui.screens.FoldPosture
import com.aura.foldmusic.ui.screens.FullScreenStageView
import com.aura.foldmusic.ui.screens.rememberFoldDisplayInfo
import kotlin.math.sqrt

class MainActivity : ComponentActivity(), SensorEventListener {

    private val controller get() = AuraApplication.instance.controller
    private var sensorManager: SensorManager? = null
    private var lastShakeMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // True 100% physical edge-to-edge (draws behind status bar, gesture bar, and display cutout)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager

        setContent {
            AuraFoldRoot(activity = this)
        }
    }

    override fun onResume() {
        super.onResume()
        controller.refreshPermissions()
        controller.refreshOutputDevices()
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { accel ->
            sensorManager?.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onPause() {
        sensorManager?.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !controller.uiState.value.glowSettings.shakeToShuffleColors) return
        val x = event.values[0] / SensorManager.GRAVITY_EARTH
        val y = event.values[1] / SensorManager.GRAVITY_EARTH
        val z = event.values[2] / SensorManager.GRAVITY_EARTH
        val gForce = sqrt((x * x + y * y + z * z).toDouble())
        val now = System.currentTimeMillis()
        if (gForce > 2.55 && (now - lastShakeMs) > 1200L) {
            lastShakeMs = now
            controller.triggerControlHaptic()
            controller.shuffleRandomGlowColors()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        runCatching { startActivity(intent) }
    }

    fun updateKeepScreenOn(keepOn: Boolean) {
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
private fun AuraFoldRoot(activity: MainActivity) {
    val controller = AuraApplication.instance.controller
    val state by controller.uiState.collectAsState()
    val foldInfo = rememberFoldDisplayInfo(activity)
    val isUnfolded = foldInfo.posture != FoldPosture.COVER_FOLDED

    // Sync Fold posture immediately -> Unfolded gets Full-Screen Stage + Edge Lights; Closed gets Cover Hardware Decks with ZERO edge lighting!
    LaunchedEffect(isUnfolded) {
        controller.updateFoldUnfoldedState(isUnfolded)
    }

    // Keep screen awake in Unfolded Stage / Flex Nightstand Mode when enabled
    LaunchedEffect(isUnfolded, state.glowSettings.keepScreenOnInStage) {
        activity.updateKeepScreenOn(isUnfolded && state.glowSettings.keepScreenOnInStage)
    }

    // Native Android Back Gesture inside Settings Hub (Category -> Home -> Close)
    BackHandler(enabled = state.showSettingsSheet) {
        if (state.selectedSettingsCategory != null) {
            controller.selectSettingsCategory(null)
        } else {
            controller.closeSettings()
        }
    }

    // File Pickers & Permission Launchers
    val localAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) controller.importLocalAudioUris(uris)
    }

    val customWallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) controller.setCustomWallpaperUri(uri)
    }

    val lrcPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) controller.importLocalLrcFile(uri)
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.refreshPermissions()
    }

    val onRequestAudioAndNotif: () -> Unit = {
        audioPermLauncher.launch(
            arrayOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS
            )
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Automatic Z Fold 8 Experience:
        // - Unfolded (Open) -> Straight into Full-Screen Stage!
        // - Folded (Closed Cover Screen) -> Tactile Hardware Decks (Vinyl Record Player / Classic iPod / Cassette Tape)!
        AnimatedContent(targetState = isUnfolded, label = "fold_posture_root") { open ->
            if (open) {
                FullScreenStageView(
                    state = state,
                    controller = controller,
                    foldInfo = foldInfo,
                    onImportLocalAudio = { localAudioPicker.launch(arrayOf("audio/*")) }
                )
            } else {
                CoverScreenDecksView(
                    state = state,
                    controller = controller
                )
            }
        }

        // Unified Drill-Down Settings Hub (opened from the single top-left ⚙️ Gear button)
        AnimatedVisibility(
            visible = state.showSettingsSheet,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .then(
                        if (isUnfolded) Modifier.width(520.dp).fillMaxHeight(0.86f)
                        else Modifier.fillMaxSize()
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(if (isUnfolded) 0.dp else 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
            ) {
                AuraSettingsHubView(
                    state = state,
                    controller = controller,
                    onImportLocalAudio = { localAudioPicker.launch(arrayOf("audio/*")) },
                    onPickCustomWallpaper = { customWallpaperPicker.launch(arrayOf("image/*")) },
                    onImportLrcFile = { lrcPicker.launch(arrayOf("*/*")) },
                    onRequestOverlayPermission = { activity.openOverlayPermissionSettings() },
                    onRequestNotificationListenerPermission = { activity.openNotificationListenerSettings() },
                    onRequestAudioPermission = onRequestAudioAndNotif,
                    onClose = { controller.closeSettings() }
                )
            }
        }

        // True Full-Screen AGSL Edge Lighting — UNFOLDED ONLY (0% edge lighting on closed cover screen!)
        val systemEdgeActive = state.overlayServiceRunning && state.canDrawOverlays && state.glowSettings.showAcrossAllApps
        if (isUnfolded && state.glowSettings.isEnabled && !systemEdgeActive) {
            InAppEdgeLightOverlay(
                state = controller.edgeLightState,
                wakeTrigger = Triple(state.glowSettings, state.isPlaying, state.activeGlowColors)
            )
        }
    }
}
