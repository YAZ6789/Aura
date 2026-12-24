package com.aura.foldmusic.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.MotionWallpaperPreset
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.TapeMachine
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodEra
import com.aura.foldmusic.ui.screens.decks.TurntableDesign
import com.aura.foldmusic.ui.screens.settings.MovingDrawing

// The tilted cards and the looks under them came in one commit of their own, "Player cards with depth, and each player's
// looks under its card". To go back to the flat cards without looks: git revert that commit. Nothing else depends on it.

/** One look of a player: a spot of color, a letter or a small wallpaper under its card. */
internal class CardLook(
    val title: String, val colors: List<Color> = emptyList(), val letter: String = "", val paper: MotionWallpaperPreset? = null,
    val isChosen: Boolean, val pick: (GlowSettings) -> GlowSettings
)

/** The looks a player of the outer screen can have. */
internal fun GlowSettings.looksOf(deck: CoverDeckStyle): List<CardLook> = when (deck) {
    CoverDeckStyle.VINYL -> turntables()
    CoverDeckStyle.IPOD -> IpodEra.entries.flatMap { era -> era.skins.map { s -> CardLook("${era.title}, ${s.title}", listOf(s.body, s.wheel), isChosen = s.id == ipodSkinId) { it.copy(ipodSkinId = s.id) } } }
    CoverDeckStyle.CASSETTE -> CassetteDesign.entries.map { d -> CardLook(d.title, d.swatches, isChosen = d == CassetteDesign.byId(cassetteDesignId)) { it.copy(cassetteDesignId = d.id) } }
    CoverDeckStyle.MINI -> listOf(
        CardLook("Same as inside", letter = "=", isChosen = miniBackground == null) { it.copy(miniBackground = null) },
        CardLook("Album cover", letter = "\u266A", isChosen = miniBackground == StageBackgroundMode.ALBUM_ART_MOTION) { it.copy(miniBackground = StageBackgroundMode.ALBUM_ART_MOTION) }
    ) + MotionWallpaperPreset.entries.map { w ->
        CardLook(w.title, paper = w, isChosen = miniBackground == StageBackgroundMode.MOTION_WALLPAPER && miniWallpaper == w) { it.copy(miniBackground = StageBackgroundMode.MOTION_WALLPAPER, miniWallpaper = w) }
    }
}

/** The looks a screen of the open phone can have. */
internal fun GlowSettings.looksOf(screen: InnerScreen): List<CardLook> = when (screen) {
    InnerScreen.RECORD -> turntables()
    InnerScreen.ITUNES -> listOf(false to "Classic", true to "Dark").map { (dark, name) ->
        CardLook(name, if (dark) listOf(Color(0xFF26282C), Color(0xFF5B9BE8)) else listOf(Color(0xFFD9DCE1), Color(0xFF3F7FD0)), isChosen = libraryDark == dark) { it.copy(libraryDark = dark) }
    }
    InnerScreen.TAPE -> TapeMachine.entries.map { m -> CardLook(m.title, letter = if (m == TapeMachine.BOOMBOX) "A" else "B", isChosen = m == tapeMachine) { it.copy(tapeMachine = m) } }
    InnerScreen.PLAYER -> listOf(CardLook("Album cover", letter = "\u266A", isChosen = backgroundMode == StageBackgroundMode.ALBUM_ART_MOTION) { it.copy(backgroundMode = StageBackgroundMode.ALBUM_ART_MOTION) }) +
        MotionWallpaperPreset.entries.map { w ->
            CardLook(w.title, paper = w, isChosen = backgroundMode == StageBackgroundMode.MOTION_WALLPAPER && motionWallpaper == w) { it.copy(backgroundMode = StageBackgroundMode.MOTION_WALLPAPER, motionWallpaper = w) }
        }
    InnerScreen.COVERS -> emptyList()
}

private fun GlowSettings.turntables() = TurntableDesign.entries.map { d ->
    CardLook(d.title, listOf(d.plinth, d.accent), isChosen = d == TurntableDesign.byId(turntableDesignId)) { it.copy(turntableDesignId = d.id) }
}

/** The looks of the player in front, in a row under its card. A tap changes the card at once. */
@Composable
internal fun CardLooks(looks: List<CardLook>, controller: AuraController, modifier: Modifier) {
    if (looks.isEmpty()) return
    val chosen = looks.indexOfFirst { it.isChosen }
    val list = rememberLazyListState((chosen - 2).coerceAtLeast(0))
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LazyRow(state = list, contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(looks) { _, look ->
                val on by animateFloatAsState(if (look.isChosen) 1f else 0f, spring(0.55f, 600f), label = "chosen")
                Box(
                    Modifier.size(54.dp).selectable(look.isChosen, remember { MutableInteractionSource() }, null, role = Role.RadioButton) {
                        if (look.isChosen) return@selectable
                        controller.updateGlowSettings(look.pick)
                        controller.haptics.mechanicalClick(controller.uiState.value.glowSettings.hapticControls)
                    }.semantics { contentDescription = look.title }.drawBehind {
                        drawCircle(Color.White, size.minDimension * (0.40f + 0.06f * on), alpha = on.coerceIn(0f, 1f), style = Stroke(2.5.dp.toPx()))
                    }, contentAlignment = Alignment.Center
                ) { Spot(look, Modifier.clearAndSetSemantics {}.size(40.dp).graphicsLayer { val s = 0.92f + 0.08f * on; scaleX = s; scaleY = s }) }
            }
        }
        Text(looks.getOrNull(chosen)?.title.orEmpty(), color = CardInk.copy(alpha = 0.80f), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Spot(look: CardLook, modifier: Modifier) = Box(modifier.clip(CircleShape).background(Color(0xFF2A2C31)), contentAlignment = Alignment.Center) {
    if (look.paper != null) MovingDrawing(look.paper)
    if (look.letter.isNotEmpty()) Text(look.letter, color = CardInk, fontSize = 19.sp, fontWeight = FontWeight.Black)
    if (look.colors.isNotEmpty()) Box(Modifier.fillMaxSize().drawBehind {
        val r = size.minDimension / 2
        // The body, lit from above, with the second color as a button in it
        drawCircle(Brush.verticalGradient(listOf(lerp(look.colors[0], Color.White, 0.24f), look.colors[0], lerp(look.colors[0], Color.Black, 0.20f))), r)
        drawCircle(Color.Black.copy(alpha = 0.25f), r * 0.40f, center + Offset(0f, r * 0.05f))
        drawCircle(look.colors[1], r * 0.38f)
    })
    Box(Modifier.fillMaxSize().border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape))
}
