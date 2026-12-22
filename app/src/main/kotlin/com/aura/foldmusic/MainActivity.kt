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
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.aura.foldmusic.models.OpeningAnimation
import com.aura.foldmusic.rendering.InAppEdgeLightOverlay
import com.aura.foldmusic.ui.screens.AuraOpeningView
import com.aura.foldmusic.ui.screens.AuraSettingsHubView
import com.aura.foldmusic.ui.screens.CoverScreenDecksView
import com.aura.foldmusic.ui.screens.FoldPosture
import com.aura.foldmusic.ui.screens.FullScreenStageView
import com.aura.foldmusic.ui.screens.LibraryView
import com.aura.foldmusic.ui.screens.rememberFoldDisplayInfo
import kotlin.math.sqrt

class MainActivity : ComponentActivity(), SensorEventListener {

    private val controller get() = AuraApplication.instance.controller
    private var sensorManager: SensorManager? = null
    private var lastShakeMs = 0L

    /** Which opening animation to play; the number makes every opening its own. */
    var opening by mutableStateOf<Opening?>(null)
    private var openings = 0
    private var leftAtMs = 0L

    data class Opening(val id: Int, val short: Boolean)

    private fun playOpening(short: Boolean) {
        val choice = controller.uiState.value.glowSettings.openingAnimation
        val motionOff = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        if (motionOff || choice == OpeningAnimation.OFF || (short && choice == OpeningAnimation.FRESH_START)) return
        opening = Opening(++openings, short)
    }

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

        if (savedInstanceState == null && !controller.spotify.handleRedirect(intent?.data)) playOpening(short = false)

        setContent {
            AuraFoldRoot(activity = this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (controller.spotify.handleRedirect(intent.data)) leftAtMs = 0L
    }

    override fun onStart() {
        super.onStart()
        // Not after the screen was off, and not after a quick trip to a permission page
        val away = SystemClock.elapsedRealtime() - leftAtMs
        if (leftAtMs > 0L && away > 20_000L) playOpening(short = away < 5 * 60_000L)
        leftAtMs = 0L
    }

    override fun onStop() {
        super.onStop()
        val screenOn = (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        leftAtMs = if (screenOn) SystemClock.elapsedRealtime() else 0L
        opening = null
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
        controller.openMusicAccessSettings()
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

    // Closed: hide the status and navigation bars so the iPod / turntable fills the whole cover screen
    // (swipe in from the edge to peek at them). Open: bring them back.
    LaunchedEffect(isUnfolded) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (isUnfolded) {
            bars.show(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Keep screen awake in Unfolded Stage / Flex Nightstand Mode when enabled
    LaunchedEffect(isUnfolded, state.glowSettings.keepScreenOnInStage) {
        activity.updateKeepScreenOn(isUnfolded && state.glowSettings.keepScreenOnInStage)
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

    var revealed by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(activity.opening) { revealed = if (activity.opening == null) 1f else 0f }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
      // The app comes forward a little as the opening parts
      Box(Modifier.fillMaxSize().graphicsLayer { val s = 0.90f + 0.10f * revealed; scaleX = s; scaleY = s }) {
        // Automatic Z Fold 8 Experience:
        // - Unfolded (Open) -> Straight into Full-Screen Stage!
        // - Folded (Closed Cover Screen) -> Tactile Hardware Decks (Vinyl Record Player / Classic iPod / Cassette Tape)!
        AnimatedContent(
            targetState = isUnfolded,
            transitionSpec = {
                // Opening spreads out from the hinge; closing gathers back in
                (fadeIn(tween(420, delayMillis = 60)) + scaleIn(spring(0.88f, 210f), initialScale = if (targetState) 0.86f else 1.10f)) togetherWith fadeOut(tween(180))
            },
            label = "fold_posture_root"
        ) { open ->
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

        // Spotify library, laid out like the original iTunes
        AnimatedVisibility(
            visible = state.showLibrary,
            enter = slideInVertically(spring(0.90f, 300f)) { it / 5 } + fadeIn(tween(220)) + scaleIn(spring(0.90f, 300f), initialScale = 0.94f),
            exit = slideOutVertically(tween(240)) { it / 6 } + fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            LibraryView(state, controller, isUnfolded, onClose = controller::closeLibrary)
        }

        // Settings: the whole cover screen, or a panel over the dimmed big screen
        AnimatedVisibility(visible = state.showSettingsSheet && isUnfolded, enter = fadeIn(tween(260)), exit = fadeOut(tween(220))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(remember { MutableInteractionSource() }, null) { controller.closeSettings() })
        }
        val widePanel = LocalConfiguration.current.screenWidthDp >= 800
        AnimatedVisibility(
            visible = state.showSettingsSheet,
            enter = slideInVertically(spring(0.88f, 320f)) { it / 4 } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(240)) { it / 5 } + fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .then(
                        if (isUnfolded) Modifier.widthIn(max = if (widePanel) 900.dp else 560.dp).fillMaxWidth(0.95f).fillMaxHeight(0.94f)
                        else Modifier.fillMaxSize()
                    )
                    .then(if (isUnfolded) Modifier else Modifier.background(Color(0xFF1B1A18)))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .then(
                        if (isUnfolded) Modifier.clip(RoundedCornerShape(28.dp)).border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.dp))
                        else Modifier
                    )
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

        activity.opening?.let { opening ->
            key(opening.id) {
                AuraOpeningView(
                    glow = state.activeGlowColors.map { it.composeColor },
                    short = opening.short,
                    onLand = { if (opening.short) controller.haptics.deckSwitchThump(state.glowSettings.hapticControls) else controller.haptics.opening(state.glowSettings.hapticControls) },
                    onReveal = { revealed = it },
                    onDone = { activity.opening = null }
                )
            }
        }
    }
}
