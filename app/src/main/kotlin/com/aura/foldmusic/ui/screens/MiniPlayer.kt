package com.aura.foldmusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.MotionArtworkView
import com.aura.foldmusic.ui.components.artSpot

/** The buttons for lyrics, queue and artist stand right above the strip for changing players. */
private val DockBottom = PlayerSwitcher.EDGE + 4.dp
private val AboveDock = DockBottom + 66.dp

/**
 * The player of the inner screen, made small for the outer one, with the same wallpaper, colors and keys: a large cover,
 * or the lyrics, the queue or the artist with the cover beside the title.
 */
@Composable
internal fun MiniPlayer(state: AuraUiState, controller: AuraController, onImportLocalAudio: () -> Unit) {
    val gs = state.glowSettings
    val accent by stageAccent(state)
    val calm by controller.calmState.collectAsState() // the background doesn't show the time
    val clock by rememberClock()
    val showsPanel = gs.miniPanel && !(state.stageRightPanel == StageRightPanel.LYRICS && !gs.showLyrics)
    fun showPanel(on: Boolean) = controller.updateGlowSettings { it.copy(miniPanel = on) }
    fun open(panel: StageRightPanel) {
        controller.triggerControlHaptic()
        if (showsPanel && state.stageRightPanel == panel) { showPanel(false); return }
        controller.setStageRightPanel(panel)
        controller.updateGlowSettings { it.copy(miniPanel = true, showLyrics = it.showLyrics || panel == StageRightPanel.LYRICS) }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        StageBackdropLayer(calm, accent)
        AnimatedContent(
            showsPanel,
            transitionSpec = {
                (fadeIn(tween(320, delayMillis = 60)) + scaleIn(spring(0.86f, 300f), initialScale = if (targetState) 1.04f else 0.95f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(240), targetScale = if (targetState) 0.95f else 1.04f))
            },
            label = "mini", modifier = Modifier.fillMaxSize()
        ) { panel ->
            if (panel) Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = AboveDock), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    MotionArtworkView(
                        bitmap = state.currentArtwork, fallbackColors = state.activeGlowColors, isPlaying = state.isPlaying, enableMotion = false, cornerRadius = 12.dp,
                        modifier = Modifier.size(64.dp).artSpot(CoverDeckStyle.MINI.name).clickable(onClickLabel = "Large cover") { controller.triggerControlHaptic(); showPanel(false) }
                    )
                    Column(Modifier.weight(1f)) {
                        Text(state.currentTrack?.title ?: "Nothing playing", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(state.currentTrack?.artist ?: "Start a song in any music app", color = Color.White.copy(alpha = 0.78f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (canLike(state, controller)) HeartKey(state, controller)
                }
                RightContentStage(state, controller, onImportLocalAudio, Modifier.weight(1f).fillMaxWidth())
                StageControlsBlock(state, controller, accent, showHeader = false, showVolume = false, onArtistClick = {})
            }
            else Box(Modifier.fillMaxSize().swipeToSkip(gs.swipeArtToSkip, controller)) {
                val spot = Modifier.artSpot(CoverDeckStyle.MINI.name)
                if (gs.backgroundMode == StageBackgroundMode.ALBUM_ART_MOTION) FadingArt(state, fadeDown = true, Modifier.fillMaxWidth().aspectRatio(1f).then(spot))
                else Box(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 58.dp, bottom = AboveDock + 240.dp), contentAlignment = Alignment.Center) {
                    MotionArtworkView(
                        bitmap = state.currentArtwork, fallbackColors = state.activeGlowColors, isPlaying = state.isPlaying, enableMotion = true, cornerRadius = 26.dp,
                        modifier = Modifier.aspectRatio(1f).then(spot).border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(26.dp))
                    )
                }
                StageControlsBlock(
                    state, controller, accent, onArtistClick = { open(StageRightPanel.ARTIST) },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = AboveDock)
                )
            }
        }

        // A little shade, so the clock is still there on a white cover
        Box(Modifier.fillMaxWidth().height(96.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent))))
        Box(Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 20.dp)) { StageClock(gs.stageClockStyle, clock) }
        Box(Modifier.align(Alignment.TopStart).padding(top = 12.dp, start = 20.dp)) { ConnectKey(state, controller) }
        BottomRightPanelDock(showsPanel, state.stageRightPanel, ::open, Modifier.align(Alignment.BottomCenter).padding(bottom = DockBottom))
    }
}
