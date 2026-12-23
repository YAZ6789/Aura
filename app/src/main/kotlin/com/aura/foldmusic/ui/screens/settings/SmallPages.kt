package com.aura.foldmusic.ui.screens.settings

import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.pm.PackageManager
import android.Manifest
import com.aura.foldmusic.TroubleLog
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.HapticStrength
import com.aura.foldmusic.models.OpenTo
import com.aura.foldmusic.models.OpeningAnimation
import com.aura.foldmusic.models.LaptopPlayer
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraGlyph
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.screens.HingeReadout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Asks once, in place, before something is gone for good. */
@Composable
internal fun Confirm(question: String, yes: String, onNo: () -> Unit, onYes: () -> Unit) {
    Column(Modifier.padding(horizontal = Edge, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Paper.Raised).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Label(question, maxLines = 4)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Keep", Modifier.weight(1f), strong = false, onClick = onNo)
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

    SwitchRow("showLyrics", "Lyrics on the big screen", "When off, the album cover sits in the middle", gs.showLyrics) { v -> controller.updateGlowSettings { it.copy(showLyrics = v) } }
    Line()
    SwitchRow("floating", "Lyrics over other apps", "A small bar with the current line. Drag it where you like.", gs.showFloatingLyricsBar) { v ->
        controller.updateGlowSettings { it.copy(showFloatingLyricsBar = v) }
        if (v && !state.canDrawOverlays) onRequestOverlayPermission()
    }
    if (gs.showFloatingLyricsBar && !state.canDrawOverlays) AccessRow("Allow Aura on top", "Your phone needs you to turn this on", false, onRequestOverlayPermission)

    Group("Lyrics timing", "Lyrics early or late on Bluetooth? Nudge them here. This applies to every song.") {
        SliderRow(
            "timing", delayWords(gs.lyricDelay).replaceFirstChar { it.uppercase() }, gs.lyricDelay.toFloat(), -2f..2f,
            shown = "", marks = 40, snap = true, fromCenter = true
        ) { v -> controller.updateGlowSettings { it.copy(lyricDelay = (v * 10).roundToInt() / 10.0) } }
        Row(Modifier.padding(horizontal = Edge)) {
            Note("Earlier", Modifier.weight(1f))
            Note("Later")
        }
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
            controller.clearOfflineVault()
        } else ActionRow(
            if (nothing) "Saved lyrics and covers" else "Clear saved lyrics",
            if (nothing) "Nothing yet. Songs you play are kept for offline." else "${count(v.cachedLyricsCount, "song")}, ${count(v.cachedArtworkCount, "cover")} and ${count(v.cachedArtistsCount, "artist")} kept for offline",
            AuraIcons.Trash, key = "saved", ending = null
        ) { if (!nothing) confirming = true }
    }
}

private fun count(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

// ---------------------------------------------------------------------------------------------------------------------
// Touch & sound
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun TouchPage(state: AuraUiState, controller: AuraController) {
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
    Group("Gestures") {
        SwitchRow("swipe", "Swipe the cover to change songs", "On the big screen, left or right", gs.swipeArtToSkip) { v -> controller.updateGlowSettings { it.copy(swipeArtToSkip = v) } }
        Line()
        SwitchRow("shake", "Shake for new colors", "A quick shake gives the edge lights surprise colors", gs.shakeToShuffleColors) { v -> controller.updateGlowSettings { it.copy(shakeToShuffleColors = v) } }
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
// Fold & battery
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun FoldPage(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    val battery = state.batteryStatus
    val context = LocalContext.current
    // Without this the alert has no way to show
    var testNext by remember { mutableStateOf(false) }
    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed -> if (allowed && testNext) controller.testBatteryNotification() }
    fun notifying(test: Boolean): Boolean {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) { testNext = test; askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS) }
        return allowed
    }

    Group("What you see first") {
        Label("When I open the phone", Modifier.padding(horizontal = Edge).padding(bottom = 10.dp))
        Box(Modifier.findable("openTo")) { Segments(OpenTo.entries.map { it to it.title }, gs.openTo) { v -> controller.updateGlowSettings { it.copy(openTo = v) } } }
        Label("When I start Aura on the big screen", Modifier.padding(horizontal = Edge).padding(top = 18.dp, bottom = 10.dp))
        Box(Modifier.findable("startWith")) { Segments(OpenTo.entries.map { it to it.title }, gs.startWith) { v -> controller.updateGlowSettings { it.copy(startWith = v) } } }
        Note("Your covers are always one tap away, on the button next to the gear.", Modifier.padding(horizontal = Edge).padding(top = 12.dp, bottom = 14.dp))
    }
    Line()
    SwitchRow("flex", "Half-folded mode", "Stand the phone like a laptop, or hold it like a book", gs.flexModeEnabled) { v -> controller.updateGlowSettings { it.copy(flexModeEnabled = v) } }
    if (gs.flexModeEnabled) {
        Note(
            when {
                !HingeReadout.hasSensor -> "This phone doesn't tell apps its hinge angle, so this only works if the system reports it."
                else -> HingeReadout.angle?.let { "Hinge now: ${it.roundToInt()}°. It starts below 158°." } ?: "Fold the phone a little to see its angle here."
            }, Modifier.padding(horizontal = Edge).padding(bottom = 12.dp)
        )
        Line()
        Label("On the lower half", Modifier.padding(horizontal = Edge, vertical = 12.dp))
        Box(Modifier.findable("flexPlayer")) {
            Segments(LaptopPlayer.entries.map { it to if (it == LaptopPlayer.PLAIN) "Plain" else it.title }, gs.laptopPlayer) { v -> controller.updateGlowSettings { it.copy(laptopPlayer = v) } }
        }
        Box(Modifier.height(14.dp))
        Line()
        SwitchRow("nightClock", "Night clock by itself", "From 10 at night to 7, when the half-folded phone is left alone for three minutes. The moon button starts it any time.", gs.nightClockAlone) { v -> controller.updateGlowSettings { it.copy(nightClockAlone = v) } }
    }
    Line()
    Column(Modifier.findable("nightLight").fillMaxWidth().padding(horizontal = Edge, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label("Night light on the closed phone")
        Note("Swipe along the bottom edge, past the tape player. Slide up or down for the light. On the iPod it is also under Extras.")
    }
    Line()
    SwitchRow("stayOpen", "Stay open when I close the phone", "Aura goes straight to the cover screen, no swipe needed", gs.stayOpenWhenClosed) { v -> controller.updateGlowSettings { it.copy(stayOpenWhenClosed = v) } }
    Line()
    SwitchRow("awake", "Keep the screen on", "While Aura is open on the big screen", gs.keepScreenOnInStage) { v -> controller.updateGlowSettings { it.copy(keepScreenOnInStage = v) } }

    Group("Opening animation", "The Aura logo when the app starts.") {
        Box(Modifier.findable("opening")) {
            Segments(listOf(OpeningAnimation.EVERY_TIME to "Every time", OpeningAnimation.FRESH_START to "Fresh start", OpeningAnimation.OFF to "Off"), gs.openingAnimation) { o -> controller.updateGlowSettings { it.copy(openingAnimation = o) } }
        }
        if (gs.openingAnimation == OpeningAnimation.FRESH_START) Note("Only after Aura was fully closed.", Modifier.padding(horizontal = Edge).padding(top = 10.dp))
    }

    Group("Battery", "${battery.percentage}%, ${if (battery.isOnBattery) "not charging" else "plugged in"}") {
        SwitchRow("eco", "Save power on battery", "Edge lights move a little less smoothly and use about half the power", gs.ecoModeOnBattery) { v -> controller.updateGlowSettings { it.copy(ecoModeOnBattery = v) } }
        Line()
        SwitchRow("lowBattery", "Low battery alert", on = gs.lowBatteryAlertEnabled) { v -> if (v) notifying(test = false); controller.updateGlowSettings { it.copy(lowBatteryAlertEnabled = v) } }
        if (gs.lowBatteryAlertEnabled) {
            SliderRow("alertAt", "Tell me at", gs.lowBatteryThreshold.toFloat(), 5f..50f, shown = "${gs.lowBatteryThreshold}%", marks = 9, snap = true) { v ->
                controller.updateGlowSettings { it.copy(lowBatteryThreshold = (v / 5f).roundToInt() * 5) }
            }
            ActionRow("Send a test alert", ending = null) { if (notifying(test = true)) controller.testBatteryNotification() }
            Line()
            SwitchRow("sleepLights", "Turn lights off below ${gs.lowBatteryThreshold}%", "They come back when you charge", gs.autoSleepOnLowBattery) { v -> controller.updateGlowSettings { it.copy(autoSleepOnLowBattery = v) } }
        }
    }

    More(setOf("shift")) {
        SwitchRow("shift", "Protect the screen", "Moves the clock a tiny bit now and then so it never leaves a mark", gs.oledBurnInShift) { v -> controller.updateGlowSettings { it.copy(oledBurnInShift = v) } }
    }

    // Only there when something did go wrong
    val trouble = remember { TroubleLog.report(context) }
    if (trouble != null) Group("If Aura closed by itself", "This stays on your phone until you paste it somewhere.") {
        ActionRow("Copy the report", "What went wrong and when", key = "report", ending = null) {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Aura report", trouble))
        }
    }
}
