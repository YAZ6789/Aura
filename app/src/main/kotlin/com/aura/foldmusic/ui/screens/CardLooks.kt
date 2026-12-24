package com.aura.foldmusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.MotionWallpaperPreset
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodControls
import com.aura.foldmusic.ui.screens.decks.IpodEra
import com.aura.foldmusic.ui.screens.decks.IpodMaterial
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.TurntableDesign
import com.aura.foldmusic.ui.screens.settings.MovingDrawing
import kotlin.math.min

// The tilted cards and the looks under them came in one commit of their own, "Player cards with depth, and each player's
// looks under its card". To go back to the flat cards without looks: git revert that commit. Nothing else depends on it.

/** One look of a player: a spot of color, a letter or a small wallpaper under its card. */
internal class CardLook(
    val title: String, val colors: List<Color> = emptyList(), val letter: String = "", val paper: MotionWallpaperPreset? = null, val skin: IpodSkin? = null,
    val isChosen: Boolean, val pick: (GlowSettings) -> GlowSettings
)

/** The looks a player of the outer screen can have. */
internal fun GlowSettings.looksOf(deck: CoverDeckStyle): List<CardLook> = when (deck) {
    CoverDeckStyle.VINYL -> turntables()
    CoverDeckStyle.IPOD -> IpodEra.entries.flatMap { era -> era.skins.map { s -> CardLook("${era.title}, ${s.title}", listOf(s.body, s.wheel), skin = s, isChosen = s.id == ipodSkinId) { it.copy(ipodSkinId = s.id) } } }
    CoverDeckStyle.CASSETTE -> tapes()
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
    InnerScreen.TAPE -> tapes()
    InnerScreen.PLAYER -> listOf(CardLook("Album cover", letter = "\u266A", isChosen = backgroundMode == StageBackgroundMode.ALBUM_ART_MOTION) { it.copy(backgroundMode = StageBackgroundMode.ALBUM_ART_MOTION) }) +
        MotionWallpaperPreset.entries.map { w ->
            CardLook(w.title, paper = w, isChosen = backgroundMode == StageBackgroundMode.MOTION_WALLPAPER && motionWallpaper == w) { it.copy(backgroundMode = StageBackgroundMode.MOTION_WALLPAPER, motionWallpaper = w) }
        }
    InnerScreen.COVERS -> emptyList()
}

private fun GlowSettings.turntables() = TurntableDesign.entries.map { d ->
    CardLook(d.title, listOf(d.plinth, d.accent), isChosen = d == TurntableDesign.byId(turntableDesignId)) { it.copy(turntableDesignId = d.id) }
}

private fun GlowSettings.tapes() = CassetteDesign.entries.map { d ->
    CardLook(d.title, d.swatches, isChosen = d == CassetteDesign.byId(cassetteDesignId)) { it.copy(cassetteDesignId = d.id) }
}

/** The looks of the player in front, in a row under its card. A tap changes the card at once. An iPod has two rows: which one it is, and the colors it comes in. */
@Composable
internal fun CardLooks(looks: List<CardLook>, controller: AuraController, modifier: Modifier) {
    if (looks.isEmpty()) return
    val chosen = looks.indexOfFirst { it.isChosen }
    fun choose(look: CardLook) {
        controller.updateGlowSettings(look.pick)
        controller.haptics.mechanicalClick(controller.uiState.value.glowSettings.hapticControls)
    }
    val ipod = looks.getOrNull(chosen)?.skin
    // Two rows take up more of the room under the card
    Column(modifier.fillMaxWidth().padding(bottom = if (ipod != null) 24.dp else 62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (ipod != null) Row(Modifier.padding(bottom = 4.dp)) {
            IpodEra.entries.forEach { era ->
                val here = era == ipod.era
                val on by animateFloatAsState(if (here) 1f else 0f, spring(0.55f, 600f), label = "model")
                Box(
                    Modifier.size(56.dp, 62.dp).selectable(here, remember { MutableInteractionSource() }, null, role = Role.Tab) {
                        // The other model in the color that comes closest to this one
                        if (!here) looks.filter { it.skin?.era == era }.minByOrNull { apart(it.skin!!.body, ipod.body) }?.let(::choose)
                    }.semantics { contentDescription = "${era.title}, ${era.year}" }.drawBehind { tinyIpod(if (here) ipod else era.skins.first(), 0.80f + 0.20f * on, 0.55f + 0.45f * on.coerceIn(0f, 1f)) }
                )
            }
        }
        AnimatedContent(ipod?.era, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "colors") { era ->
            val row = remember(looks, era) { looks.filter { it.skin?.era == era } }
            LazyRow(
                state = rememberLazyListState((row.indexOfFirst { it.isChosen } - 2).coerceAtLeast(0)),
                contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(row) { look ->
                    val on by animateFloatAsState(if (look.isChosen) 1f else 0f, spring(0.55f, 600f), label = "chosen")
                    Box(
                        Modifier.size(54.dp).selectable(look.isChosen, remember { MutableInteractionSource() }, null, role = Role.RadioButton) { if (!look.isChosen) choose(look) }
                            .semantics { contentDescription = look.title }.drawBehind {
                                drawCircle(Color.White, size.minDimension * (0.40f + 0.06f * on), alpha = on.coerceIn(0f, 1f), style = Stroke(2.5.dp.toPx()))
                            }, contentAlignment = Alignment.Center
                    ) { Spot(look, Modifier.clearAndSetSemantics {}.size(40.dp).graphicsLayer { val s = 0.92f + 0.08f * on; scaleX = s; scaleY = s }) }
                }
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

/** How far one color is from another. */
private fun apart(a: Color, b: Color) = ColorLab.distance(RGBColor(a.red.toDouble(), a.green.toDouble(), a.blue.toDouble()), RGBColor(b.red.toDouble(), b.green.toDouble(), b.blue.toDouble()))

/** An iPod no larger than a fingertip: its outline, screen and controls are enough to tell the models apart. */
private fun DrawScope.tinyIpod(skin: IpodSkin, scale: Float, alpha: Float) {
    val era = skin.era
    val h = size.height * 0.86f * scale
    val w = h * when (era) { IpodEra.NANO -> 0.43f; IpodEra.MINI -> 0.56f; else -> 0.61f }
    val left = center.x - w / 2
    val top = center.y - h / 2
    val round = CornerRadius(w * when (era) { IpodEra.NANO -> 0.10f; IpodEra.MINI -> 0.20f; else -> 0.14f })
    val body = if (era.material == IpodMaterial.ANODIZED_TUBE) Brush.horizontalGradient(listOf(lerp(skin.body, Color.Black, 0.30f), lerp(skin.body, Color.White, 0.26f), skin.body, lerp(skin.body, Color.Black, 0.34f)), left, left + w)
        else Brush.verticalGradient(listOf(lerp(skin.body, Color.White, 0.20f), skin.body, lerp(skin.body, Color.Black, 0.12f)), top, top + h)
    drawRoundRect(body, Offset(left, top), Size(w, h), round, alpha = alpha)
    drawRoundRect(Color.White.copy(alpha = 0.34f * alpha), Offset(left, top), Size(w, h), round, style = Stroke(1.dp.toPx()))
    // The screen
    val across = w * if (era == IpodEra.NANO) 0.76f else era.screenWidth * 0.94f
    val tall = if (era == IpodEra.NANO) h * 0.45f else across * 0.72f
    val y = top + (w - across) / 2 * if (era == IpodEra.MINI) 1.5f else 1f
    drawRoundRect(if (era.colorScreen) Color(0xFF14181F) else era.lcdPaper, Offset(center.x - across / 2, y), Size(across, tall), CornerRadius(w * 0.05f), alpha = alpha)
    if (era.colorScreen) drawRect(Brush.verticalGradient(listOf(Color(0xFF8CC1F0), Color(0xFF3E78B8)), y, y + tall), Offset(center.x - across * 0.43f, y + tall * 0.10f), Size(across * 0.86f, tall * 0.80f), alpha = alpha)
    // The wheel, with four round buttons above it on the third one, and a ring of buttons on the first
    val below = top + h - (y + tall)
    val r = min(w * if (era == IpodEra.NANO) 0.34f else 0.33f, below * 0.42f)
    val middle = Offset(center.x, if (era.controls == IpodControls.BUTTON_ROW) top + h - r * 1.25f else y + tall + below / 2)
    if (era.controls == IpodControls.BUTTON_ROW) for (i in 0..3) drawCircle(lerp(skin.legend, skin.wheel, 0.3f), w * 0.055f, Offset(center.x + (i - 1.5f) * w * 0.19f, y + tall + w * 0.13f), alpha = alpha)
    val wheel = if (skin.wheel == skin.body) lerp(skin.wheel, Color.Black, 0.12f) else skin.wheel
    drawCircle(lerp(wheel, Color.Black, 0.05f), r, middle, alpha = alpha)
    drawCircle(Color.Black.copy(alpha = 0.22f * alpha), r, middle, style = Stroke(1.dp.toPx()))
    if (era.controls == IpodControls.RING_BUTTONS) drawCircle(Color.Black.copy(alpha = 0.24f * alpha), r * 0.74f, middle, style = Stroke(1.dp.toPx()))
    drawCircle(skin.center, r * 0.36f, middle, alpha = alpha)
    drawCircle(Color.Black.copy(alpha = 0.18f * alpha), r * 0.36f, middle, style = Stroke(1.dp.toPx()))
}
