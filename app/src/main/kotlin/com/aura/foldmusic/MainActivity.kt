package com.aura.foldmusic

import com.aura.foldmusic.ui.screens.TapeDesk
import com.aura.foldmusic.ui.screens.StatsView
import com.aura.foldmusic.ui.screens.upperHalf
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.shuffleRandomGlowColors
import androidx.compose.animation.ExitTransition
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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aura.foldmusic.models.AlwaysOn
import com.aura.foldmusic.models.OpenTo
import com.aura.foldmusic.models.OpeningAnimation
import com.aura.foldmusic.rendering.InAppEdgeLightOverlay
import com.aura.foldmusic.ui.components.ArtSpots
import com.aura.foldmusic.ui.components.FoldMorph
import com.aura.foldmusic.ui.components.SpillReveal
import com.aura.foldmusic.ui.screens.AuraOpeningView
import com.aura.foldmusic.ui.screens.AuraSettingsHubView
import com.aura.foldmusic.ui.screens.CoverScreenDecksView
import com.aura.foldmusic.ui.screens.FoldPosture
import com.aura.foldmusic.ui.screens.FullScreenStageView
import com.aura.foldmusic.ui.screens.KeepScreenOn
import com.aura.foldmusic.ui.screens.library.LibraryView
import com.aura.foldmusic.ui.screens.ShelfView
import com.aura.foldmusic.ui.screens.isNight
import com.aura.foldmusic.ui.screens.rememberFoldDisplayInfo
import com.aura.foldmusic.ui.screens.turned
import kotlin.math.sqrt

class MainActivity : ComponentActivity(), SensorEventListener {

    private val controller get() = AuraApplication.instance.controller
    private var sensorManager: SensorManager? = null
    val continuity by lazy { FoldContinuity(this) {
        // Not when Aura was left for something else before the phone was closed
        if (stoppedAtMs == 0L || SystemClock.elapsedRealtime() - stoppedAtMs < 3_000L) controller.playPicked(closing = true)
    } }
    private var stoppedAtMs = 0L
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
        continuity.create()

        if (savedInstanceState == null && !controller.spotify.handleRedirect(intent?.data)) playOpening(short = false)

        setContent {
            AuraFoldRoot(activity = this)
        }
    }

    override fun onDestroy() {
        continuity.destroy()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (controller.spotify.handleRedirect(intent.data)) leftAtMs = 0L
    }

    override fun onStart() {
        super.onStart()
        touches.intValue++ // coming back counts as a touch: never to a screen that went black
        AuraApplication.instance.controller.restoreFromMinimized() // put to sleep from the notification
        // Not after the screen was off, and not after a quick trip to a permission page
        val away = SystemClock.elapsedRealtime() - leftAtMs
        if (leftAtMs > 0L && away > 20_000L) playOpening(short = away < 5 * 60_000L)
        leftAtMs = 0L
        // Something picked long ago shouldn't start by surprise
        if (stoppedAtMs > 0L && SystemClock.elapsedRealtime() - stoppedAtMs > 15_000L) controller.pick(null)
        stoppedAtMs = 0L
    }

    override fun onStop() {
        super.onStop()
        stoppedAtMs = SystemClock.elapsedRealtime()
        val screenOn = (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        leftAtMs = if (screenOn) SystemClock.elapsedRealtime() else 0L
        opening = null
        controller.setNightClock(false) // put away for the day, not found again in the evening
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        controller.setFocused(hasFocus || isInMultiWindowMode) // beside another app, Aura keeps its light to itself
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        controller.setLeaving(!isTopResumedActivity && !isInMultiWindowMode)
    }

    override fun onResume() {
        super.onResume()
        controller.setInFront(true)
        controller.refreshPermissions()
    }

    override fun onPause() {
        controller.setInFront(false)
        super.onPause()
    }

    /** The motion sensor only runs for those who shake for new colors. */
    fun watchShaking(on: Boolean) {
        sensorManager?.unregisterListener(this)
        if (on) sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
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
        controller.apps.openMusicAccess()
    }

    /** Counts the touches, for whatever waits until nobody touches the phone any more. */
    val touches = mutableIntStateOf(0)

    override fun onUserInteraction() {
        super.onUserInteraction()
        touches.intValue++
    }
}

@Composable
private fun AuraFoldRoot(activity: MainActivity) {
    val controller = AuraApplication.instance.controller
    val state by controller.calmState.collectAsState()
    val foldInfo = rememberFoldDisplayInfo(activity, state.glowSettings.flexModeEnabled, state.glowSettings.flexFlipped, activity.continuity::hinge)
    val isUnfolded = foldInfo.posture != FoldPosture.COVER_FOLDED

    // Sync Fold posture immediately -> Unfolded gets Full-Screen Stage + Edge Lights; Closed gets Cover Hardware Decks with ZERO edge lighting!
    // Said again each time Aura comes back, in case the phone was opened or closed meanwhile.
    LifecycleResumeEffect(isUnfolded) {
        controller.updateFoldUnfoldedState(isUnfolded)
        onPauseOrDispose { }
    }
    LifecycleResumeEffect(state.glowSettings.shakeToShuffleColors) {
        activity.watchShaking(state.glowSettings.shakeToShuffleColors)
        onPauseOrDispose { activity.watchShaking(false) }
    }

    // Opening the phone, or starting Aura on it, shows the song or your covers, as chosen; closing it plays what you picked
    var handledFold by remember { mutableStateOf<Boolean?>(null) }
    val first = if (handledFold == null) state.glowSettings.startWith else state.glowSettings.openTo
    var home by remember { mutableStateOf(first) }
    LaunchedEffect(isUnfolded) {
        if (isUnfolded) { home = first; controller.arrive(first) } else { controller.playPicked(closing = true); controller.closeShelf(); controller.showStats(false); controller.editTape(null) }
        handledFold = isUnfolded
    }
    LaunchedEffect(foldInfo.posture) { controller.setHalfFolded(foldInfo.isFlex, laptop = foldInfo.posture == FoldPosture.FLEX_TABLETOP) }
    val shelf = isUnfolded && !foldInfo.isFlex && (if (handledFold == true) state.showShelf else first == OpenTo.COVERS)
    // The inner screen keeps showing what it was showing while it leaves; nothing new is built just to be dropped
    val wasShelf = remember { booleanArrayOf(shelf) }
    if (isUnfolded) wasShelf[0] = shelf
    // Back leads to where you came in, and from there out of Aura
    BackHandler(enabled = isUnfolded && !foldInfo.isFlex && shelf != (home == OpenTo.COVERS)) { if (shelf) controller.closeShelf() else controller.openShelf() }

    LaunchedEffect(isUnfolded, state.glowSettings.stayOpenWhenClosed) {
        activity.continuity.update(isUnfolded, state.glowSettings.stayOpenWhenClosed)
    }

    // Closed: hide the status and navigation bars so the iPod / turntable fills the whole outer screen
    // (swipe in from the edge to peek at them). Open: bring them back.
    LaunchedEffect(isUnfolded, foldInfo.turn) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (isUnfolded && foldInfo.turn == 0) {
            bars.show(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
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
        if (uri != null) controller.details.importLyrics(uri)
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

    val turnIn = remember { Animatable(1f) }
    var turned by remember { mutableIntStateOf(foldInfo.turn) }
    LaunchedEffect(foldInfo.turn) {
        if (turned == foldInfo.turn) return@LaunchedEffect // never on arrival: a dark first frame reads as a flicker
        turned = foldInfo.turn
        turnIn.snapTo(0f)
        turnIn.animateTo(1f, tween(420))
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black).turned(foldInfo.turn).graphicsLayer { alpha = turnIn.value }) {
      // The app comes forward a little as the opening parts
      Box(Modifier.fillMaxSize().graphicsLayer { val s = 0.90f + 0.10f * revealed; scaleX = s; scaleY = s }) {
        // Automatic Z Fold 8 Experience:
        // - Unfolded (Open) -> Straight into Full-Screen Stage!
        // - Folded (Outer Screen) -> Tactile Hardware Decks (Vinyl Record Player / Classic iPod / Cassette Tape)!
        AnimatedContent(
            targetState = isUnfolded,
            transitionSpec = {
                // Never dark in between: the new screen is there from its first frame and only settles into place
                scaleIn(spring(0.92f, 170f), initialScale = if (targetState) 0.93f else 1.06f) togetherWith ExitTransition.None
            },
            label = "fold_posture_root"
        ) { open ->
            if (open) {
                AnimatedContent(
                    targetState = if (isUnfolded) shelf else wasShelf[0],
                    transitionSpec = {
                        (fadeIn(tween(420)) + scaleIn(spring(0.90f, 240f), initialScale = if (targetState) 1.06f else 0.90f)) togetherWith
                            (fadeOut(tween(260)) + scaleOut(tween(320), targetScale = if (targetState) 0.94f else 1.10f))
                    },
                    label = "shelf"
                ) { covers ->
                    if (covers) ShelfView(state, controller)
                    else Live(controller) {
                        FullScreenStageView(
                            state = it,
                            controller = controller,
                            foldInfo = foldInfo,
                            onImportLocalAudio = { localAudioPicker.launch(arrayOf("audio/*")) }
                        )
                    }
                }
            } else {
                Live(controller) { CoverScreenDecksView(state = it, controller = controller, onImportLocalAudio = { localAudioPicker.launch(arrayOf("audio/*")) }) }
            }
        }

        FoldMorph(
            open = isUnfolded,
            target = if (isUnfolded) (if (shelf) ArtSpots.SHELF else ArtSpots.STAGE) else state.glowSettings.coverDeckStyle.name,
            art = remember(state.currentArtwork) { state.currentArtwork?.takeIf { !it.isRecycled }?.asImageBitmap() },
            enabled = !state.showLibrary && !state.showSettingsSheet && !state.showStats && state.tapeOnDesk == null && !foldInfo.isFlex,
            onLand = { controller.haptics.deckSwitchThump(state.glowSettings.hapticControls) }
        )

        // Spotify library, laid out like the original iTunes
        SpillReveal(state.showLibrary) { LibraryView(state, controller, isUnfolded, onClose = controller::closeLibrary) }

        // The month's record, and the desk where tapes are made
        val rise = fadeIn(tween(260)) + scaleIn(spring(0.88f, 300f), initialScale = 0.94f)
        val sink = fadeOut(tween(200)) + scaleOut(tween(240), targetScale = 0.96f)
        AnimatedVisibility(state.showStats && isUnfolded, enter = rise, exit = sink) { StatsView(state, controller) }
        var lastTape by remember { mutableStateOf(state.tapeOnDesk) }
        LaunchedEffect(state.tapeOnDesk) { state.tapeOnDesk?.let { lastTape = it } }
        AnimatedVisibility(state.tapeOnDesk != null && isUnfolded, enter = rise, exit = sink) { (state.tapeOnDesk ?: lastTape)?.let { TapeDesk(it, state, controller) } }

        // Settings: the whole outer screen, or a panel over the dimmed inner one
        AnimatedVisibility(visible = state.showSettingsSheet && isUnfolded, enter = fadeIn(tween(260)), exit = fadeOut(tween(220))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(remember { MutableInteractionSource() }, null) { controller.closeSettings() })
        }
        val widePanel = LocalConfiguration.current.screenWidthDp >= 800 && foldInfo.turn == 0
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

        // True Full-Screen AGSL Edge Lighting — UNFOLDED ONLY (0% edge lighting on closed outer screen!)
        // Standing like a laptop, they stay around the upper half; the lower one is something to touch.
        val laptop = foldInfo.posture == FoldPosture.FLEX_TABLETOP
        if (isUnfolded && state.glowSettings.isEnabled && (laptop || !state.lightsOverApps)) {
            InAppEdgeLightOverlay(
                state = controller.edgeLightState,
                wakeTrigger = listOf(state.glowSettings, state.isPlaying, state.activeGlowColors, state.showShelf, foldInfo.isFlex),
                modifier = if (laptop) Modifier.upperHalf(foldInfo.hingeStartPx) else Modifier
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

        val gs = state.glowSettings
        KeepScreenOn(
            activity.window,
            on = !state.nightClock && (gs.alwaysOn == AlwaysOn.BOTH || (isUnfolded && gs.alwaysOn == AlwaysOn.INNER)), // the night clock stays on by itself, until morning
            playing = state.isPlaying,
            patient = foldInfo.posture == FoldPosture.FLEX_TABLETOP && gs.nightClockAlone && remember(state.isPlaying, activity.touches.intValue) { isNight() }
        ) { activity.touches.intValue }
    }
}

/** Passes on the player with its clock running, so only what shows the time follows it. */
@Composable
private fun Live(controller: AuraController, content: @Composable (AuraUiState) -> Unit) {
    val state by controller.uiState.collectAsState()
    content(state)
}
