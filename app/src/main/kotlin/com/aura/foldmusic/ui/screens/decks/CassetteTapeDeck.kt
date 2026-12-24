package com.aura.foldmusic.ui.screens.decks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import kotlin.math.max
import kotlinx.coroutines.delay

/** The closed Fold 8 as a portable tape player: the cassette in its door on top, the keys below. */
@Composable
fun CassetteTapeDeck(state: AuraUiState, controller: AuraController, onTable: Boolean = false) {
    val on = state.glowSettings.hapticControls
    val haptics = controller.haptics
    val design = CassetteDesign.byId(state.glowSettings.cassetteDesignId)
    val mixtape = mixtapeIn(state, controller)
    val tape = rememberTape(state, controller)
    val motion = tape.motion
    val progress = (state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f)
    val playing = state.isPlaying && state.hasActiveTrack
    val colors = remember(state.albumPalette) { printed(state.albumPalette) }
    val accent = if (design.front == TapeFront.GLASS) colors[0] else design.accent

    var notice by remember { mutableStateOf<String?>(null) }
    var noticeTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(noticeTick) { if (noticeTick > 0) { delay(1600); notice = null } }

    fun changeLook() {
        val next = CassetteDesign.entries[(design.ordinal + 1) % CassetteDesign.entries.size]
        controller.updateGlowSettings { it.copy(cassetteDesignId = next.id) }
        notice = next.title
        noticeTick++
    }

    val door: @Composable (Dp) -> Unit = { width ->
        val pad = width * 0.040f
        val cassetteW = width - pad * 2
        Box(Modifier.size(width, cassetteW * TapeGeometry.HEIGHT + pad * 2).door(design), contentAlignment = Alignment.Center) {
            val glass = remember(design) { Modifier.doorGlass(design) }
            CassetteInDoor(design, state, tape, mixtape, cassetteW)
            Box(Modifier.fillMaxSize().then(glass))
        }
    }

    val controls: @Composable (Modifier, Dp) -> Unit = { modifier, unit ->
        val connect = { haptics.mechanicalClick(on); controller.connectSpotify() }
        val counter = TapeGeometry.counter(progress)
        Column(modifier, verticalArrangement = Arrangement.SpaceBetween) {
            if (design.front == TapeFront.GLOW) GlowPanel(design, state, notice, tape.isSideB, motion, counter, Modifier.fillMaxWidth().height(unit * 0.385f), connect)
            else {
                Row(Modifier.fillMaxWidth().height(unit * 0.150f), horizontalArrangement = Arrangement.spacedBy(unit * 0.030f)) {
                    TapeCounter(design, counter, Modifier.width(unit * 0.235f).fillMaxHeight(), accent)
                    when (design.front) {
                        TapeFront.NEEDLES -> {
                            NeedleMeter("L", motion.levelLeft::floatValue, Modifier.weight(1f).fillMaxHeight())
                            NeedleMeter("R", motion.levelRight::floatValue, Modifier.weight(1f).fillMaxHeight())
                        }
                        TapeFront.POINTERS -> PointerMeter(motion, Modifier.weight(1f).fillMaxHeight())
                        TapeFront.GLASS -> FrostMeter(colors, motion, Modifier.weight(1f).fillMaxHeight())
                        TapeFront.HOLES -> HoleMeter(design, motion, Modifier.weight(1f).fillMaxHeight())
                        else -> LightMeter(design, motion, Modifier.weight(1f).fillMaxHeight())
                    }
                }
                TapeDisplay(design, state, notice, tape.isSideB, Modifier.fillMaxWidth().height(unit * 0.195f), connect)
            }
            KeyBed(design, Modifier.fillMaxWidth().height(unit * 0.245f)) { slot ->
                val press = { haptics.heavyDeckKey(on) }
                val release = { haptics.buttonReleaseTick(on) }
                TapeKey(design, slot, "Rewind. Tap for previous song, hold to wind back", "REW", KeyGlyph.REWIND, press, release,
                    onTap = { controller.previousTrack() }, onHold = { tape.startWind(-1) }, onHoldEnd = tape::endWind)
                TapeKey(design, slot, if (playing) "Pause" else "Play", "PLAY", KeyGlyph.PLAY, press, release, latched = playing, accent = accent, onTap = tape::playOrPause)
                TapeKey(design, slot, "Fast forward. Tap for next song, hold to wind ahead", "FF", KeyGlyph.FORWARD, press, release,
                    onTap = { controller.nextTrack() }, onHold = { tape.startWind(1) }, onHoldEnd = tape::endWind)
                TapeKey(design, slot, if (playing) "Stop" else "Turn the tape over", "STOP/EJECT", KeyGlyph.STOP, press, release, onTap = tape::stopOrTurnOver)
                TapeKey(design, slot, "Change player", "STYLE", KeyGlyph.STYLE, press, release, special = true, accent = accent, onTap = { changeLook() })
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
        val w = maxWidth
        val h = maxHeight
        val top = (cutout + 4.dp).coerceAtLeast(h * 0.022f)
        val bottom = if (onTable) 24.dp else 58.dp // clear of the deck-switching swipe strip
        if (w > h * 1.05f) {
            val doorW = min(w * 0.54f, (h - top - bottom) / 0.665f)
            val doorH = doorW * 0.665f
            PlayerBody(design, colors, h)
            Row(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = top, bottom = bottom), Arrangement.spacedBy(22.dp), Alignment.CenterVertically) {
                door(doorW)
                BoxWithConstraints(Modifier.weight(1f).height(doorH)) { controls(Modifier.fillMaxSize(), min(maxWidth, maxHeight / 0.66f)) }
            }
        } else {
            val side = w * 0.036f
            val unit = min(w, (h - top - bottom) / 1.33f)
            val doorW = unit - side * 2
            val doorH = (doorW * 0.92f) * TapeGeometry.HEIGHT + doorW * 0.08f
            PlayerBody(design, colors, top + doorH + unit * 0.030f)
            Column(Modifier.fillMaxSize().padding(top = top, bottom = bottom), horizontalAlignment = Alignment.CenterHorizontally) {
                door(doorW)
                Spacer(Modifier.height(unit * 0.070f))
                controls(Modifier.width(doorW).weight(1f), unit)
            }
        }
    }
}
