package com.aura.foldmusic.ui.screens.settings

import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.Manifest
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.versionOf
import androidx.compose.ui.platform.LocalContext
import android.content.ClipboardManager
import android.content.ClipData
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.AlwaysOn
import com.aura.foldmusic.models.HapticStrength
import com.aura.foldmusic.models.OpeningAnimation
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraGlyph
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Asks once, in place, before something is gone for good. */
@Composable
internal fun Confirm(question: String, yes: String, onNo: () -> Unit, no: String = "Keep", onYes: () -> Unit) {
    val view = remember { BringIntoViewRequester() }
    // It is taller than the row it stands in for; the page has to know its new height first
    LaunchedEffect(Unit) { withFrameNanos {}; view.bringIntoView() }
    Column(Modifier.bringIntoViewRequester(view).padding(horizontal = Edge, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Paper.Raised).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Label(question, maxLines = 4)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(no, Modifier.weight(1f), strong = false, onClick = onNo)
            PillButton(yes, Modifier.weight(1f), onClick = onYes)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Lyrics
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun LyricsPage(state: AuraUiState, controller: AuraController, onImportLrcFile: () -> Unit, onRequestOverlayPermission: () -> Unit) {
    val gs = state.glowSettings
    var confirming by remember { mutableStateOf(false) }

    SwitchRow("showLyrics", "Lyrics on the inner screen", "When off, the album cover sits in the middle", gs.showLyrics) { v -> controller.updateGlowSettings { it.copy(showLyrics = v) } }
    Line()
    SwitchRow("floating", "Lyrics over other apps", "A small bar with the current line. Drag it where you like.", gs.showFloatingLyricsBar) { v ->
        controller.updateGlowSettings { it.copy(showFloatingLyricsBar = v) }
        if (v && !state.canDrawOverlays) onRequestOverlayPermission()
    }
    if (gs.showFloatingLyricsBar && !state.canDrawOverlays) AccessRow("Allow Aura on top", "Your phone needs you to turn this on", false, onRequestOverlayPermission)

    Group("Lyrics timing", "Lyrics early or late on Bluetooth? Nudge them here. This applies to every song.") {
        SliderRow(
            "timing", delayWords(gs.lyricDelay).replaceFirstChar { it.uppercase() }, gs.lyricDelay.toFloat(), -2f..2f,
            suggested = Usual.lyricsInTime, shown = "", steps = 40, fromCenter = true
        ) { v -> controller.updateGlowSettings { it.copy(lyricDelay = (v * 10).roundToInt() / 10.0) } }
        Ends("Earlier", "Later")
        if (gs.lyricDelay != 0.0) Box(Modifier.padding(top = 8.dp)) {
            ButtonsRow { PillButton("Back to normal", strong = false) { controller.updateGlowSettings { it.copy(lyricDelay = 0.0) } } }
        }
    }

    Group("Saved on this phone") {
        ActionRow("Add a lyrics file", "An .lrc file for the song that's playing", AuraIcons.Lyrics, key = "lrc", ending = AuraIcons.Plus, onClick = onImportLrcFile)
        Line()
        val v = state.vaultStats
        val nothing = v.cachedLyricsCount + v.cachedArtworkCount + v.cachedArtistsCount == 0
        if (confirming) Confirm("Clear saved lyrics and covers? Aura gets them again as you play, but lyrics files you added are gone for good.", "Clear", { confirming = false }) {
            confirming = false
            controller.details.clearVault()
        } else ActionRow(
            if (nothing) "Saved lyrics and covers" else "Clear saved lyrics",
            if (nothing) "Nothing yet. Songs you play are kept for offline." else "${count(v.cachedLyricsCount, "song")}, ${count(v.cachedArtworkCount, "cover")} and ${count(v.cachedArtistsCount, "artist")} kept for offline",
            AuraIcons.Trash, key = "saved", ending = null
        ) { if (!nothing) confirming = true }
    }
}

private fun count(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

// ---------------------------------------------------------------------------------------------------------------------
// Sounds and vibration
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun SoundPage(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    val haptics = controller.haptics
    val on = gs.hapticControls

    SwitchRow("vibration", "Vibration", "Small taps you feel when you turn, press and slide things", on) { v -> controller.updateGlowSettings { it.copy(hapticControls = v) } }

    Column(Modifier.graphicsLayer { alpha = if (on) 1f else 0.4f }) {
        Group("Strength") {
            Box(Modifier.findable("strength")) {
                Segments(HapticStrength.entries.map { it to it.title }, gs.hapticStrength) { s ->
                    controller.updateGlowSettings { it.copy(hapticStrength = s) }
                    haptics.heavyDeckKey(on)
                }
            }
        }
        Group("Feel it", if (on) "Tap one to try it." else "Turn vibration on to try these.") {
            Row(Modifier.padding(horizontal = Edge).fillMaxWidth().height(116.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeelTile("Wheel", AuraIcons.CoverScreen, Modifier.weight(1f)) { repeat(7) { haptics.clickWheelTick(on); delay(55) } }
                FeelTile("Key", AuraIcons.Play, Modifier.weight(1f)) { haptics.heavyDeckKey(on); delay(260); haptics.keyPop(on) }
                FeelTile("Needle", AuraIcons.RecordPlayer, Modifier.weight(1f)) { haptics.needleDrop(on) }
                FeelTile("Tape", AuraIcons.Tape, Modifier.weight(1f)) { haptics.tapeFlipLatch(on) }
            }
        }
    }

    Group("Sound and beat") {
        SwitchRow("click", "iPod wheel click", "The little tick a real iPod makes as the wheel turns", gs.wheelClickSound) { v -> controller.updateGlowSettings { it.copy(wheelClickSound = v) } }
        Line()
        SwitchRow("pulse", "Feel the beat", "A soft tap on strong drum hits while music plays", gs.hapticBeatFeedback) { v -> controller.updateGlowSettings { it.copy(hapticBeatFeedback = v) } }
    }
}

@Composable
private fun FeelTile(name: String, glyph: AuraGlyph, modifier: Modifier, play: suspend () -> Unit) {
    val kit = LocalKit.current
    val scope = rememberCoroutineScope()
    val bump = remember { Animatable(1f) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        modifier = modifier.fillMaxHeight().graphicsLayer { scaleX = bump.value; scaleY = bump.value }
            .clip(RoundedCornerShape(20.dp)).background(Paper.Raised)
            .clickable(remember { MutableInteractionSource() }, null) {
                scope.launch { play() }
                scope.launch { bump.snapTo(0.9f); bump.animateTo(1f, spring(0.35f, 500f)) }
            }
    ) {
        AuraIcon(glyph, null, tint = Paper.Ink, accent = kit.accent, size = 32.dp)
        Note(name, color = Paper.Ink)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Battery
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun BatteryPage(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    val battery = state.batteryStatus
    // Without this the alert has no way to show
    var testNext by remember { mutableStateOf(false) }
    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        controller.refreshPermissions()
        if (allowed && testNext) controller.testBatteryNotification()
    }
    fun notifying(test: Boolean): Boolean {
        if (!state.canNotify) { testNext = test; askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS) }
        return state.canNotify
    }

    Group(
        "Always on",
        if (gs.alwaysOn == AlwaysOn.OFF) "The screen goes dark when your phone's own screen timeout says so."
        else "The screen stays on while music plays, charging or not, until you lock the phone. About a minute after you pause, it goes dark."
    ) {
        Box(Modifier.findable("awake")) { Segments(AlwaysOn.entries.map { it to it.title }, gs.alwaysOn) { v -> controller.updateGlowSettings { it.copy(alwaysOn = v) } } }
    }

    Group("Battery", "${battery.percentage}%, ${if (battery.isOnBattery) "not charging" else "plugged in"}") {
        SwitchRow("eco", "Save power on battery", "Edge lights move a little less smoothly and use about half the power", gs.ecoModeOnBattery) { v -> controller.updateGlowSettings { it.copy(ecoModeOnBattery = v) } }
        Line()
        SwitchRow("lowBattery", "Low battery alert", on = gs.lowBatteryAlertEnabled) { v -> if (v) notifying(test = false); controller.updateGlowSettings { it.copy(lowBatteryAlertEnabled = v) } }
        if (gs.lowBatteryAlertEnabled) {
            SliderRow("alertAt", "Tell me at", gs.lowBatteryThreshold.toFloat(), 5f..50f, Usual.battery, shown = "${gs.lowBatteryThreshold}%", steps = 9) { v ->
                controller.updateGlowSettings { it.copy(lowBatteryThreshold = (v / 5f).roundToInt() * 5) }
            }
            ActionRow("Send a test alert", ending = null) { if (notifying(test = true)) controller.testBatteryNotification() }
            Line()
            SwitchRow("sleepLights", "Turn lights off below ${gs.lowBatteryThreshold}%", "They come back when you charge", gs.autoSleepOnLowBattery) { v -> controller.updateGlowSettings { it.copy(autoSleepOnLowBattery = v) } }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Permissions
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun PermissionsPage(
    state: AuraUiState,
    controller: AuraController,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationListenerPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit
) {
    // Once refused for good, Android doesn't ask again; then its own page for Aura is the only way
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed -> controller.refreshPermissions(); if (!allowed) controller.apps.openAppInfo() }
    Column(Modifier.findable("permissions")) {
        AccessRow("Notification access", "Shows the song that Spotify or another app is playing", state.isNotificationAccessEnabled, onRequestNotificationListenerPermission)
        Line()
        AccessRow("Microphone", "Lets the edge lights hear the music your phone plays. Nothing is recorded.", state.hasAudioPermission, onRequestAudioPermission)
        Line()
        AccessRow("Display over other apps", "For edge lights and lyrics outside Aura", state.canDrawOverlays, onRequestOverlayPermission)
        Line()
        AccessRow("Notifications", "For the low battery alert", state.canNotify) { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    Group {
        Line()
        ActionRow("Open app info", "Android's own page for Aura", ending = AuraIcons.OpenOutside) { controller.apps.openAppInfo() }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// About Aura
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun AboutPage(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    val context = LocalContext.current

    Column(Modifier.findable("version").fillMaxWidth().padding(horizontal = Edge, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label("Version")
        Note(remember { versionOf(context) })
    }
    Line()
    Group("Getting around") {
        Column(Modifier.findable("gestures").padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Tip("Settings", "Hold any quiet part of a player, and its own settings open. On the iPod, hold the center button.")
            Tip("Change players", "Swipe up from the bottom edge and rest there. Then swipe through the players and tap the one you want.")
            Tip("Change the record", "Put it in its sleeve, flick through the others and let go: the one that stops in front goes on by itself. A tap takes any of them at once.")
            Tip("Pick for later", "On the inner record player, slide the record into its sleeve. Pick one of your covers and close the phone: it starts to play.")
        }
    }

    Group("Opening animation", "The Aura logo when the app starts.") {
        Box(Modifier.findable("opening")) {
            Segments(listOf(OpeningAnimation.EVERY_TIME to "Every time", OpeningAnimation.FRESH_START to "Fresh start", OpeningAnimation.OFF to "Off"), gs.openingAnimation) { o -> controller.updateGlowSettings { it.copy(openingAnimation = o) } }
        }
        if (gs.openingAnimation == OpeningAnimation.FRESH_START) Note("Only after Aura was fully closed.", Modifier.padding(horizontal = Edge).padding(top = 10.dp))
    }

    BackupGroup(controller)

    // Only there when something did go wrong
    val trouble = remember { TroubleLog.report(context) }
    if (trouble != null) Group("If Aura closed by itself", "This stays on your phone until you paste it somewhere.") {
        ActionRow("Copy the report", "What went wrong and when", key = "report", ending = null) {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Aura report", trouble))
        }
    }
}

@Composable
private fun BackupGroup(controller: AuraController) {
    var asking by remember { mutableStateOf(false) }
    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { if (it != null) controller.saveBackup(it) }
    val read = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) controller.restoreBackup(it) }
    Group("Backup", "One file with your settings, mixtapes, listening, game scores and own lyrics files. After restoring it on a new phone, log in to Spotify and pick your own wallpaper photo again.") {
        ActionRow("Back up", "Choose where to keep the file", key = "backup", ending = null) { write.launch("Aura backup ${LocalDate.now()}.json") }
        Line()
        if (asking) Confirm("Restore a backup? It replaces your settings. Everything else is added to what's here.", "Choose file", { asking = false }, "Cancel") { asking = false; read.launch(arrayOf("*/*")) }
        else ActionRow("Restore", "From a file you saved before", key = "restore", ending = null) { asking = true }
    }
}

@Composable
private fun Tip(title: String, words: String) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Label(title)
    Note(words)
}
