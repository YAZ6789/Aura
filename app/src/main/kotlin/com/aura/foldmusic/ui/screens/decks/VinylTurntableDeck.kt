package com.aura.foldmusic.ui.screens.decks

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.ShelfTab
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.artSpot
import com.aura.foldmusic.ui.components.paced
import com.aura.foldmusic.ui.components.partOf
import com.aura.foldmusic.ui.components.rememberPosition
import com.aura.foldmusic.ui.screens.CoversView
import com.aura.foldmusic.ui.screens.HeartKey
import com.aura.foldmusic.ui.screens.ShelfMotion
import com.aura.foldmusic.ui.screens.Sleeve
import com.aura.foldmusic.ui.screens.canLike
import com.aura.foldmusic.ui.screens.sleeves
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.flow.collectLatest

enum class TurntableDesign(
    val id: String,
    val title: String,
    val plinth: Color,
    val accent: Color,
    val ink: Color,
    val inkSoft: Color,
    val platter: Color
) {
    MIDNIGHT("midnight", "Midnight", Color(0xFF1B1D22), Color(0xFFFFA84C), Color(0xFFF3F4F6), Color(0xFFA0A7B4), Color(0xFF6E747F)),
    WALNUT("walnut", "Walnut 1974", Color(0xFF7A4A2A), Color(0xFFE7B566), Color(0xFFFFF3E0), Color(0xFFE6CBAA), Color(0xFFC9CCD0)),
    CLUB("club", "Club silver", Color(0xFFB4B8BE), Color(0xFFE5321F), Color(0xFF14161A), Color(0xFF41464E), Color(0xFFAEB3BA)),
    STUDIO("studio", "Studio white", Color(0xFFEFEEEA), Color(0xFFEE6A1F), Color(0xFF1D1E20), Color(0xFF66696E), Color(0xFFD3D4D4)),
    SUITCASE("suitcase", "Suitcase teal", Color(0xFF2B7F80), Color(0xFFE2B45C), Color(0xFFFFF6E4), Color(0xFFCDE5E0), Color(0xFF26282B));

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id } ?: MIDNIGHT
    }
}

enum class RecordStyle(val id: String, val title: String) {
    BLACK("black", "Black vinyl"),
    TINTED("tinted", "Album color"),
    SPLATTER("splatter", "Splatter"),
    PICTURE("picture", "Picture disc");

    fun swatches(palette: List<Color>): List<Color> {
        val a = palette.getOrElse(0) { Color(0xFF38BDF8) }
        val b = palette.getOrElse(1) { Color(0xFFF472B6) }
        return when (this) {
            BLACK -> listOf(Color(0xFF111215))
            TINTED -> listOf(a)
            SPLATTER -> listOf(Color(0xFFF1EEE6), a, b)
            PICTURE -> listOf(a, b)
        }
    }

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id } ?: BLACK
    }
}

/**
 * Real tonearm geometry, in units of the deck width. The needle sits exactly on the groove for the current
 * position in the song, and dropping it somewhere else on the record plays from there.
 */
internal object ArmGeometry {
    const val HEIGHT = 0.97f
    val spindle = Offset(0.50f, 0.487f)
    val pivot = Offset(0.885f, 0.13f)
    const val PLATTER = 0.412f
    const val VINYL = 0.393f
    const val LABEL = 0.143f
    const val OUTER_GROOVE = 0.374f
    const val INNER_GROOVE = 0.170f
    const val ARM = 0.61f
    const val REST = -2f

    private val base = spindle - pivot
    private val d = hypot(base.x, base.y)
    private val baseAngle = atan2(base.y, base.x)

    /** Arm rotation in degrees (0 = straight down) that puts the needle [radius] from the spindle. */
    fun angleFor(radius: Float): Float {
        val c = ((d * d + ARM * ARM - radius * radius) / (2 * d * ARM)).coerceIn(-1f, 1f)
        return ((baseAngle - acos(c)) * 180f / PI).toFloat() - 90f
    }

    fun angleForProgress(p: Float) = angleFor(OUTER_GROOVE + (INNER_GROOVE - OUTER_GROOVE) * p.coerceIn(0f, 1f))

    fun needle(angle: Float): Offset {
        val a = (angle + 90f) * PI / 180
        return pivot + Offset((cos(a) * ARM).toFloat(), (sin(a) * ARM).toFloat())
    }

    /** Song position under the needle, or null when it is not over the record. */
    fun progressAt(angle: Float): Float? {
        val r = (needle(angle) - spindle).let { hypot(it.x, it.y) }
        if (r > VINYL + 0.012f) return null
        return ((OUTER_GROOVE - r) / (OUTER_GROOVE - INNER_GROOVE)).coerceIn(0f, 0.985f)
    }
}

/** Where a player is: on the closed phone, on the lower half of one that stands like a laptop, or on the whole inner screen. */
enum class DeckPlace { OUTER, TABLE, INNER }

/** A turntable that fills the whole outer screen, the lower half of the open phone, or all of it: then with a like and all the lyrics. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VinylTurntableDeck(state: AuraUiState, controller: AuraController, at: DeckPlace = DeckPlace.OUTER) {
    val inside = at == DeckPlace.INNER
    val scope = rememberCoroutineScope()
    val haptics = state.glowSettings.hapticControls
    val design = TurntableDesign.byId(state.glowSettings.turntableDesignId)
    val record = RecordStyle.byId(state.glowSettings.recordStyleId)
    val glow = state.activeGlowColors.firstOrNull()?.composeColor ?: design.accent
    val palette = state.albumPalette.map { it.composeColor }
    val swap = remember(Unit) { RecordSwap(scope) }
    val face = if (swap.visitor != null) swap.art else state.currentArtwork
    val context = LocalContext.current
    LaunchedEffect(swap.visitor) { swap.visitor?.takeIf { swap.art == null }?.artworkUrl?.let { url -> AuraImageCache.load(context, url)?.let { swap.art = it } } }
    val art = remember(face) { face?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val onPlatter = swap.place == RecordPlace.PLATTER

    val progress = state.currentTime.partOf(state.duration)
    val position = rememberPosition(controller, state.currentTime)
    val spin = remember { mutableFloatStateOf(0f) }
    var scratching by remember { mutableStateOf(false) }
    var draggedArm by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(Unit) { onDispose { if (scratching) controller.cancelScrubbing() } }

    val playing by rememberUpdatedState(state.isPlaying && state.hasActiveTrack)
    val held by rememberUpdatedState(scratching || !onPlatter)
    val seen by rememberUpdatedState(LocalSeen.current)
    LaunchedEffect(Unit) {
        var speed = 0f
        // Once the record has run out, nothing moves until it plays again; out of sight it stands still
        snapshotFlow { seen to (playing && !held) }.collectLatest { (visible, turning) ->
            if (visible) paced { dt ->
                if (held) speed = 0f else {
                    speed += ((if (playing) 200f else 0f) - speed) * (dt * if (playing) 3.2f else 1.9f).coerceAtMost(1f) // 33⅓ rpm
                    if (speed > 0.3f) spin.floatValue = (spin.floatValue + speed * dt) % 360f
                }
                turning || speed > 0.3f
            }
        }
    }

    val settledArm = animateFloatAsState(
        if (playing && onPlatter) (ArmGeometry.angleForProgress(progress) * 10).roundToInt() / 10f else ArmGeometry.REST,
        // Lowered with care, but quickly out of the way when the record is taken off
        spring(dampingRatio = if (onPlatter) 0.9f else 1f, stiffness = if (onPlatter) 60f else 420f), label = "arm"
    )
    // Read where it is drawn or touched, so a moving arm never makes the whole deck be put together again
    val arm = { draggedArm ?: settledArm.value }
    val armAside by remember { derivedStateOf { (draggedArm ?: settledArm.value) < ArmGeometry.REST + 4f } }

    // ---- Changing the record ----
    val library by controller.spotify.state.collectAsState()
    val playlists = state.glowSettings.shelfShowsPlaylists
    val covers = remember(state.currentTrack, state.currentArtwork, library.playlists, library.albums, library.isLoggedIn, playlists) { sleeves(state, library, playlists) }
    val motion = remember(playlists) { ShelfMotion() }
    motion.count = covers.size
    var turned by remember { mutableStateOf<Sleeve?>(null) }
    var facing by remember { mutableStateOf(false) }

    fun putBack() = swap.land { controller.haptics.needleDrop(haptics) }
    fun tuck() {
        controller.spotify.refreshIfOld()
        motion.glide(scope, 0)
        // On the inner screen all the covers come out of its sleeve
        swap.tuck { controller.haptics.buttonReleaseTick(haptics); if (inside) controller.openShelf() }
    }
    /** How far the covers have come out of the sleeve. */
    val out = remember { Animatable(0f) }
    if (inside) LaunchedEffect(state.showShelf) { if (state.showShelf && swap.place != RecordPlace.SLEEVE) swap.tuck() }
    fun take(s: Sleeve) = if (s.isNow) swap.pull(null) else swap.pull(s, s.art ?: AuraImageCache.peek(s.artworkUrl))
    fun play(s: Sleeve, track: LibraryTrack? = null) {
        facing = false
        if (!s.isNow) controller.playFromLibrary(s.key, track?.uri)
        putBack()
    }
    /** An album from beside the record: the old record goes to its [tile], and the new one comes from there. */
    fun putOn(c: LibraryCollection, tile: LayoutCoordinates?) {
        val stage = swap.stage?.takeIf { it.isAttached } ?: return controller.play(c)
        val w = stage.size.width.toFloat()
        val from = tile?.takeIf { it.isAttached }
        controller.haptics.deckSwitchThump(haptics)
        swap.change(
            Sleeve(c.uri, c.title, c.subtitle, c.artworkUrl), AuraImageCache.peek(c.artworkUrl),
            if (from != null) stage.localPositionOf(from, Offset(from.size.width / 2f, from.size.width / 2f)) - ArmGeometry.spindle * w else Offset(w, 0f),
            if (from != null) from.size.width / (w * ArmGeometry.VINYL * 2) else 0.3f, there = { controller.play(c) }
        ) { controller.haptics.needleDrop(haptics) }
    }
    BackHandler(enabled = swap.open && LocalSeen.current) { if (facing) facing = false else putBack() }

    val stage: @Composable (Dp) -> Unit = { w ->
        Box(
            Modifier
                .size(w, w * ArmGeometry.HEIGHT)
                .onGloballyPositioned { swap.stage = it }
                .turntableGestures(
                    arm = arm,
                    loaded = onPlatter,
                    onLift = { controller.haptics.settingsLongPress(haptics); swap.lift() },
                    onCarry = swap::carry,
                    onPutDown = { near -> if (near) putBack() else tuck() },
                    tick = { controller.haptics.vinylScratchTick(haptics) },
                    onArm = { draggedArm = it },
                    onArmDropped = { angle ->
                        draggedArm = null
                        val at = ArmGeometry.progressAt(angle)
                        controller.haptics.needleDrop(haptics)
                        if (at != null && state.hasActiveTrack) {
                            controller.seekTo(at * controller.uiState.value.duration)
                            if (!controller.uiState.value.isPlaying) controller.togglePlayPause()
                        } else if (controller.uiState.value.isPlaying) controller.togglePlayPause()
                    },
                    onTap = {
                        if (!onPlatter) putBack() else {
                        controller.haptics.needleDrop(haptics)
                        if (state.hasActiveTrack) controller.togglePlayPause() else controller.connectSpotify()
                        }
                    },
                    onScratch = { deg ->
                        if (!scratching) { scratching = true; controller.beginScrubbing() }
                        spin.floatValue = (spin.floatValue + deg) % 360f
                        val s = controller.uiState.value
                        if (s.duration > 1.0) controller.scrubPreview(((s.currentTime + deg / 360.0 * 18.0) / s.duration).toFloat())
                    },
                    onScratchEnd = {
                        scratching = false
                        val s = controller.uiState.value
                        controller.endScrubbing((s.currentTime / max(1.0, s.duration)).toFloat())
                    }
                )
        ) {
            Platter(design, w, spin::floatValue)
            Box(Modifier.fillMaxSize().zIndex(if (!onPlatter && armAside) 1f else 0f).graphicsLayer {
                translationX = swap.shift.x
                translationY = swap.shift.y
                scaleX = swap.scale
                scaleY = swap.scale
                transformOrigin = TransformOrigin(ArmGeometry.spindle.x, ArmGeometry.spindle.y / ArmGeometry.HEIGHT)
                alpha = if (swap.place == RecordPlace.SLEEVE) 0f else 1f
            }) { Record(record, art, palette, w, if (inside) InnerScreen.RECORD.name else CoverDeckStyle.VINYL.name, spin::floatValue) }
            Box(Modifier.fillMaxSize().drawBehind { drawArm(design, arm(), playing && onPlatter, draggedArm != null || !onPlatter) })
        }
    }

    // Beside the record there is room for the lyrics, the playlist and albums, under it only for a line
    val panel: @Composable (Modifier, Boolean) -> Unit = { modifier, words ->
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
            val likes = canLike(state, controller)
            val heart = inside && likes
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (heart) Spacer(Modifier.size(52.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    PanelText(state.currentTrack?.title ?: "Drop the needle to start", design.ink, if (inside) 25f else 21f, FontWeight.Bold)
                    PanelText(
                        state.currentTrack?.artist ?: if (state.isNotificationAccessEnabled) "Play a song in any music app" else "Connect your music first",
                        design.inkSoft, if (inside) 17f else 15f, FontWeight.Medium
                    )
                }
                if (heart) HeartKey(state, controller, design.ink)
            }
            if (!state.hasActiveTrack) {
                Text(
                    if (state.isNotificationAccessEnabled) "Play Spotify" else "Connect Spotify",
                    color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).drawBehind { drawRect(Color(0xFF1ED760)) }
                        .clickable { controller.haptics.mechanicalClick(haptics); controller.connectSpotify() }
                        .padding(horizontal = 22.dp, vertical = 11.dp)
                )
            } else {
                val line = state.activeLyricIndex?.let { state.currentLyrics.getOrNull(it)?.text }.orEmpty()
                if (words) RecordSide(state, controller, design, Modifier.weight(1f).padding(bottom = 12.dp), ::putOn)
                else if (state.currentLyrics.isNotEmpty() && at != DeckPlace.TABLE) Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) {
                    PanelText(line, design.ink, 16f, FontWeight.SemiBold)
                }
                Row(Modifier.padding(bottom = if (words) 20.dp else 0.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PanelText(formatPlaybackTime(state.currentTime), design.inkSoft, 12f, FontWeight.Medium)
                    Box(Modifier.weight(1f).height(4.dp).drawBehind {
                        val r = CornerRadius(size.height / 2)
                        drawRoundRect(design.ink.copy(alpha = 0.18f), cornerRadius = r)
                        drawRoundRect(if (design == TurntableDesign.MIDNIGHT) glow else design.accent, size = Size(size.width * position.doubleValue.partOf(state.duration), size.height), cornerRadius = r)
                    })
                    PanelText("-" + formatPlaybackTime(max(0.0, state.duration - state.currentTime)), design.inkSoft, 12f, FontWeight.Medium)
                }
            }
            fun click(action: () -> Unit): () -> Unit = { controller.haptics.mechanicalClick(haptics); action() }
            RecordButtons(
                RecordControls.byId(state.glowSettings.recordControlsId), design, glow,
                Transport(
                    playing, state.volume, state.isShuffleEnabled.takeIf { state.canShuffle || likes }, state.isRepeatEnabled.takeIf { state.canShuffle || likes },
                    back = click { controller.previousTrack() },
                    startStop = click { if (state.hasActiveTrack) controller.togglePlayPause() else controller.connectSpotify() },
                    next = click { controller.nextTrack() },
                    turn = controller::updateVolume,
                    detent = { controller.haptics.faderDetent(haptics) },
                    onShuffle = click(controller::toggleShuffle), onRepeat = click(controller::toggleRepeat)
                )
            )
            if (words) Spacer(Modifier.height(8.dp))
            ChangeRecord(design, art, glow, click { tuck() })
        }
    }

    // The sleeves take the place of the buttons while they are out
    val lower: @Composable (Modifier, Dp, Boolean) -> Unit = { modifier, stageW, words ->
        AnimatedContent(
            swap.open, modifier,
            transitionSpec = { (fadeIn(tween(240)) + slideInVertically(spring(0.86f, 320f)) { it / 4 }) togetherWith fadeOut(tween(140)) using null }, label = "lower"
        ) { open ->
            if (!open) panel(Modifier.fillMaxSize(), words)
            else if (inside) RecordSleeve(design, covers.firstOrNull()?.takeIf { it.isNow }, swap, stageW, Modifier.fillMaxSize().graphicsLayer { alpha = if (out.value > 0f) 0f else 1f }) { controller.haptics.mechanicalClick(haptics); tuck() }
            else RecordCrate(
                design, covers, library, playlists, swap, motion, stageW, Modifier.fillMaxSize(),
                onTab = { p -> if (p != playlists) { controller.haptics.faderDetent(haptics); controller.updateGlowSettings { it.copy(shelfShowsPlaylists = p, shelfTab = if (p) ShelfTab.PLAYLISTS else ShelfTab.ALBUMS) } } },
                onTick = { speed -> controller.haptics.clickWheelTick(haptics, speed) },
                onPull = { controller.haptics.deckSwitchThump(haptics); take(it) },
                onPeek = { controller.haptics.deckSwitchThump(haptics); swap.peek(it, it.art ?: AuraImageCache.peek(it.artworkUrl)) },
                onRelease = { if (swap.isOver((swap.stage?.size?.width ?: 0).toFloat())) play(it) else swap.tuck() },
                onTap = { take(it); play(it) },
                onTurn = { controller.haptics.mechanicalClick(haptics); controller.spotify.loadTracks(it.key); turned = it; facing = true },
                onConnect = { controller.openSettings(SettingsCategory.MUSIC) },
                onClose = ::putBack
            )
        }
    }

    var room by remember { mutableStateOf<LayoutCoordinates?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { room = it }) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
        val w = maxWidth
        val h = maxHeight
        val top = (cutout * 0.55f).coerceAtLeast(12.dp)
        val sideways = w > h * 1.05f
        val stageW = if (sideways) min(w * 0.58f, (h - top) / ArmGeometry.HEIGHT) else min(w * (if (inside) 0.90f else 1f), (h - top - (if (inside) 316.dp else 244.dp)) / ArmGeometry.HEIGHT)
        val stageH = stageW * ArmGeometry.HEIGHT
        Plinth(design, if (sideways) stageW else w, if (sideways) (h + stageH) / 2 else top + stageH, sideways, glow.takeIf { playing })
        if (sideways) {
            val edge = when (at) { DeckPlace.TABLE -> 28.dp; DeckPlace.OUTER -> 54.dp; DeckPlace.INNER -> 60.dp }
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                stage(stageW)
                lower(Modifier.weight(1f).padding(start = 32.dp, end = 28.dp, bottom = edge, top = edge).fillMaxSize(), stageW, inside)
            }
        } else {
            Column(Modifier.fillMaxSize().padding(top = top), horizontalAlignment = Alignment.CenterHorizontally) {
                stage(stageW)
                lower(Modifier.weight(1f).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = if (inside) 40.dp else 24.dp).widthIn(max = 520.dp), stageW, false)
            }
        }
        turned?.let { s ->
            val dim by animateFloatAsState(if (facing) 0.55f else 0f, tween(300), label = "dim")
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = dim) }.clickable(remember { MutableInteractionSource() }, null, enabled = facing) { facing = false })
            val side = min(w - 32.dp, h - top - 40.dp)
            // The front sleeve, seen from the middle of the deck
            val at = with(density) {
                val left = if (sideways) 0f else ((w - stageW) / 2).toPx()
                val up = if (sideways) ((h - stageH) / 2).toPx() else top.toPx()
                (swap.sleeve ?: Offset.Zero) + Offset(left, up) + ArmGeometry.spindle * stageW.toPx() - Offset(w.toPx() / 2, h.toPx() / 2)
            }
            key(s.key) {
                SleeveBack(
                    s, library, facing, at, swap.sleeveScale / 0.95f * (stageW * ArmGeometry.VINYL * 2 / side), side, Modifier.align(Alignment.Center),
                    onPlay = { song -> controller.haptics.mechanicalClick(haptics); take(s); play(s, song) }, onGone = { turned = null }
                )
            }
        }
        if (inside) CoversView(state.showShelf, out, controller, { swap.cover?.takeIf { it.isAttached }?.let { room?.localBoundingBoxOf(it, clipBounds = false) } }) {
            // Another record may have been chosen meanwhile. It is the one that comes out now
            if (swap.open) putBack()
        }
    }
}

@Composable
private fun PanelText(text: String, color: Color, size: Float, weight: FontWeight) {
    Text(
        text, color = color, fontSize = size.sp, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center, style = TextStyle(fontFeatureSettings = "tnum")
    )
}

// ---------------------------------------------------------------------------------------------------------------------
// Touch: swing the arm, tap or turn the record
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun Modifier.turntableGestures(
    arm: () -> Float,
    loaded: Boolean,
    onLift: () -> Unit,
    onCarry: (Offset) -> Unit,
    onPutDown: (Boolean) -> Unit,
    tick: () -> Unit,
    onArm: (Float) -> Unit,
    onArmDropped: (Float) -> Unit,
    onTap: () -> Unit,
    onScratch: (Float) -> Unit,
    onScratchEnd: () -> Unit
): Modifier {
    val armNow by rememberUpdatedState(arm)
    val loadedNow by rememberUpdatedState(loaded)
    val lift by rememberUpdatedState(onLift)
    val carry by rememberUpdatedState(onCarry)
    val putDown by rememberUpdatedState(onPutDown)
    val tickNow by rememberUpdatedState(tick)
    val armTo by rememberUpdatedState(onArm)
    val dropped by rememberUpdatedState(onArmDropped)
    val tapped by rememberUpdatedState(onTap)
    val scratch by rememberUpdatedState(onScratch)
    val scratchEnd by rememberUpdatedState(onScratchEnd)
    return pointerInput(Unit) {
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            val w = size.width.toFloat()
            val start = first.position / w
            val tip = ArmGeometry.needle(armNow())
            val onArmTube = loadedNow && distanceToSegment(start, ArmGeometry.pivot, tip) < 0.075f || (start - tip).getDistance() < 0.10f
            val onRecord = (start - ArmGeometry.spindle).getDistance() < ArmGeometry.PLATTER
            if (!onArmTube && !onRecord) return@awaitEachGesture
            first.consume()

            fun angleAround(p: Offset, c: Offset) = (atan2(p.y - c.y, p.x - c.x) * 180 / PI).toFloat()
            val center = if (onArmTube) ArmGeometry.pivot else ArmGeometry.spindle
            var last = angleAround(start, center)
            var angle = armNow()
            var moved = false
            var sinceTick = 0f
            var inHand = false
            val holdable = loadedNow && !onArmTube
            var waited = first.uptimeMillis
            while (true) {
                // Holding the record still takes it off the platter
                val event = if (holdable && !moved && !inHand) withTimeoutOrNull((HOLD_MS - (waited - first.uptimeMillis)).coerceAtLeast(1)) { awaitPointerEvent() } else awaitPointerEvent()
                if (event == null) { inHand = true; lift(); continue }
                val change = event.changes.firstOrNull { it.id == first.id } ?: break
                waited = change.uptimeMillis
                if (!change.pressed) break
                if (inHand) { carry(change.positionChange()); change.consume(); continue }
                val now = angleAround(change.position / w, center)
                if (!moved && (change.position - first.position).getDistance() > viewConfiguration.touchSlop) {
                    moved = true
                    if (!onArmTube) last = now // the needle stays exactly under the finger; the record starts from rest
                }
                if (!moved || !loadedNow) continue
                change.consume()
                var delta = now - last
                if (delta > 180) delta -= 360
                if (delta < -180) delta += 360
                last = now
                sinceTick += abs(delta)
                if (onArmTube) {
                    angle = (angle + delta).coerceIn(ArmGeometry.REST - 4f, ArmGeometry.angleFor(ArmGeometry.INNER_GROOVE))
                    armTo(angle)
                    if (sinceTick > 3f) { sinceTick = 0f; tickNow() }
                } else {
                    scratch(delta)
                    if (sinceTick > 9f) { sinceTick = 0f; tickNow() }
                }
            }
            when {
                inHand -> putDown((currentEvent.changes.firstOrNull { it.id == first.id }?.position?.let { (it - first.position).getDistance() } ?: 0f) < w * 0.30f)
                !moved -> tapped()
                onArmTube && loadedNow -> dropped(angle)
                loadedNow -> scratchEnd()
            }
        }
    }
}

private const val HOLD_MS = 420L

private fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / (ab.x * ab.x + ab.y * ab.y)).coerceIn(0f, 1f)
    return (p - (a + ab * t)).getDistance()
}

// ---------------------------------------------------------------------------------------------------------------------
// Drawing
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun Plinth(design: TurntableDesign, stageWidth: Dp, stageBottom: Dp, sideways: Boolean, glow: Color?) {
    Box(Modifier.fillMaxSize().drawWithCache {
        // Everything fitted around the platter is measured by the stage; with the buttons beside it, that is only part of the width
        val w = stageWidth.toPx()
        val h = size.height
        val base = design.plinth
        val split = stageBottom.toPx()
        val vertical = Brush.verticalGradient(listOf(base.lighter(0.09f), base, base.darker(0.20f)))
        val vignette = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.13f), Color.Transparent, Color.Black.copy(alpha = 0.20f)), Offset(w * 0.3f, h * 0.15f), h * 0.95f)
        val wood = if (design == TurntableDesign.WALNUT) DeckTexture.wood(size, base) else null
        onDrawBehind {
            when (design) {
                TurntableDesign.MIDNIGHT -> {
                    drawRect(vertical)
                    drawRect(DeckTexture.blasted, alpha = 0.30f)
                    glow?.let {
                        drawRect(Brush.radialGradient(listOf(it.copy(alpha = 0.34f), Color.Transparent), Offset(w * 0.50f, split * 0.5f), w * 0.72f))
                    }
                }
                TurntableDesign.WALNUT -> {
                    drawImage(wood!!, dstSize = IntSize(size.width.toInt() + 1, h.toInt() + 1))
                    // Champagne metal top plate let into the wood
                    val m = w * 0.028f
                    val plate = Size(w - m * (if (sideways) 1.2f else 2f), if (sideways) h - m * 2 else split - m)
                    val r = CornerRadius(w * 0.03f)
                    drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(m, m + w * 0.006f), plate, r)
                    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFE9E3D6), Color(0xFFC9C1B1), Color(0xFFDDD6C8)), Offset(m, m), Offset(w, split)), Offset(m, m), plate, r)
                    drawRoundRect(DeckTexture.brushed, Offset(m, m), plate, r, alpha = 0.75f)
                    drawRoundRect(Color.White.copy(alpha = 0.65f), Offset(m, m), plate, r, Stroke(w * 0.003f))
                }
                TurntableDesign.CLUB -> {
                    drawRect(vertical)
                    drawRect(DeckTexture.brushed, alpha = 0.95f)
                    // Strobe lamp that lights the dots on the platter edge
                    val lamp = Offset(w * 0.075f, split - w * 0.075f)
                    drawCircle(Color.Black.copy(alpha = 0.30f), w * 0.052f, lamp + Offset(0f, w * 0.008f))
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFF3A3D42), Color(0xFF0E0F11)), lamp.y - w * 0.05f, lamp.y + w * 0.05f), w * 0.048f, lamp)
                    drawCircle(design.accent.copy(alpha = if (glow != null) 1f else 0.35f), w * 0.013f, lamp + Offset(w * 0.018f, -w * 0.018f))
                }
                TurntableDesign.STUDIO -> {
                    drawRect(vertical)
                    drawRect(DeckTexture.blasted, alpha = 0.28f)
                    val seam = w * 0.0035f
                    if (sideways) {
                        drawLine(Color.Black.copy(alpha = 0.13f), Offset(w, 0f), Offset(w, h), seam)
                        drawLine(Color.White, Offset(w + seam, 0f), Offset(w + seam, h), seam)
                    } else {
                        drawLine(Color.Black.copy(alpha = 0.13f), Offset(0f, split), Offset(w, split), seam)
                        drawLine(Color.White, Offset(0f, split + seam), Offset(w, split + seam), seam)
                    }
                    drawCircle(if (glow != null) design.accent else design.accent.copy(alpha = 0.3f), w * 0.011f, Offset(w * 0.065f, split - w * 0.05f))
                }
                TurntableDesign.SUITCASE -> {
                    drawRect(vertical)
                    drawRect(DeckTexture.blasted, alpha = 1f)
                    // Cream deck board with stitched edge and brass corner studs
                    val m = w * 0.035f
                    val board = Size(w - m * (if (sideways) 0.6f else 2f), if (sideways) h - m * 2 else split - m * 1.2f)
                    val r = CornerRadius(w * 0.05f)
                    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(m, m + w * 0.007f), board, r)
                    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFF7EBD2), Color(0xFFE6D6B5))), Offset(m, m), board, r)
                    val i = m + w * 0.018f
                    drawRoundRect(
                        design.plinth.copy(alpha = 0.75f), Offset(i, i), Size(board.width - w * 0.036f, board.height - w * 0.036f), CornerRadius(w * 0.036f),
                        Stroke(w * 0.004f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.016f, w * 0.011f)))
                    )
                    if (!sideways) for (x in listOf(w * 0.10f, w * 0.90f)) {
                        val c = Offset(x, split + m * 0.5f)
                        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE9B5), Color(0xFFB57F2E)), c - Offset(w * 0.005f, w * 0.005f), w * 0.02f), w * 0.013f, c)
                    }
                }
            }
            drawRect(vignette)
        }
    })
}

@Composable
private fun Platter(design: TurntableDesign, width: Dp, spin: () -> Float) {
    Box(Modifier.size(width, width * ArmGeometry.HEIGHT).drawWithCache {
        val w = size.width
        val c = ArmGeometry.spindle * w
        val r = ArmGeometry.PLATTER * w
        val shadow = Brush.radialGradient(0.86f to Color.Black.copy(alpha = 0.60f), 1f to Color.Transparent, center = c + Offset(0f, w * 0.018f), radius = r * 1.10f)
        val felt = Brush.radialGradient(listOf(Color(0xFF22242A), Color(0xFF131418)), c, r)
        val p = design.platter
        val metal = Brush.sweepGradient(listOf(p.darker(0.35f), p.lighter(0.55f), p.darker(0.25f), p.darker(0.5f), p.lighter(0.40f), p.darker(0.2f), p.darker(0.35f)), c)
        onDrawBehind {
            drawCircle(shadow, r * 1.10f, c + Offset(0f, w * 0.018f))
            drawCircle(metal, r, c)
            drawCircle(Color.Black.copy(alpha = 0.35f), r, c, style = Stroke(w * 0.0025f))
            if (design == TurntableDesign.CLUB) rotate(spin(), c) {
                for (i in 0 until 90) {
                    val a = i * 4 * PI / 180
                    drawCircle(Color(0xFF26282C), w * 0.0036f, c + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.978f))
                }
            }
            // The mat and the pin, seen while the record is out
            val mat = ArmGeometry.VINYL * w + w * 0.004f
            drawCircle(felt, mat, c)
            for (i in 1..5) drawCircle(Color.White.copy(alpha = 0.045f), mat * (0.22f + i * 0.145f), c, style = Stroke(w * 0.002f))
            val pin = ArmGeometry.VINYL * w * 0.028f
            drawCircle(Color.Black.copy(alpha = 0.5f), pin * 1.35f, c + Offset(pin * 0.3f, pin * 0.6f))
            drawCircle(Color(0xFFC3C8D0), pin, c)
        }
    })
}

@Composable
private fun Record(style: RecordStyle, art: ImageBitmap?, palette: List<Color>, width: Dp, spot: String, spin: () -> Float) {
    val r = width * ArmGeometry.VINYL
    val label = width * ArmGeometry.LABEL
    val c1 = palette.getOrElse(0) { Color(0xFF38BDF8) }
    val c2 = palette.getOrElse(1) { Color(0xFF818CF8) }
    val c3 = palette.getOrElse(2) { Color(0xFFF472B6) }

    Box(
        Modifier.offset(width * ArmGeometry.spindle.x - r, width * ArmGeometry.spindle.y - r).size(r * 2),
        contentAlignment = Alignment.Center
    ) {
        // Everything pressed into the record turns with it
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin() }.clip(CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().drawWithCache {
                val rad = size.minDimension / 2
                val o = Offset(rad, rad)
                val random = Random(9)
                // Paint flung outward from the middle: rays that widen toward the rim, plus fine droplets
                val rays = List(130) {
                    val a = random.nextFloat() * 2 * PI
                    val from = 0.30f + random.nextFloat() * 0.45f
                    val to = (from + 0.15f + random.nextFloat() * 0.6f).coerceAtMost(1.02f)
                    val spread = (0.004f + random.nextFloat() * random.nextFloat() * 0.055f) * to
                    fun at(r: Float, side: Float) = o + Offset((cos(a) * r - sin(a) * side).toFloat(), (sin(a) * r + cos(a) * side).toFloat()) * rad
                    val path = Path().apply {
                        val p0 = at(from, 0f); val p1 = at(to, spread); val p2 = at(to, -spread); val tip = at(to + spread * 1.2f, 0f)
                        moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); quadraticTo(tip.x, tip.y, p2.x, p2.y); close()
                    }
                    path to listOf(c1, c2, c3)[random.nextInt(3)]
                }
                val drops = List(220) {
                    val a = random.nextFloat() * 2 * PI
                    val r = 0.4f + random.nextFloat() * 0.58f
                    Triple(o + Offset(cos(a).toFloat(), sin(a).toFloat()) * (rad * r), rad * (0.002f + random.nextFloat() * 0.008f), listOf(c1, c2, c3)[random.nextInt(3)])
                }
                onDrawBehind {
                    when (style) {
                        RecordStyle.BLACK -> drawCircle(Brush.radialGradient(listOf(Color(0xFF1A1B1F), Color(0xFF0C0D0F)), o, rad))
                        RecordStyle.TINTED -> {
                            drawCircle(Brush.radialGradient(listOf(c1.lighter(0.10f), c1.darker(0.18f), c1.darker(0.38f)), o, rad))
                            drawCircle(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, c2.copy(alpha = 0.32f))))
                        }
                        RecordStyle.SPLATTER -> {
                            drawCircle(Color(0xFFF1EEE6))
                            rays.forEach { (path, color) -> drawPath(path, color) }
                            drops.forEach { (at, r, color) -> drawCircle(color, r, at) }
                        }
                        RecordStyle.PICTURE -> drawCircle(Brush.linearGradient(listOf(c1, c2, c3)))
                    }
                }
            })
            if (style == RecordStyle.PICTURE && art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().drawWithCache {
                val rad = size.minDimension / 2
                val o = Offset(rad, rad)
                val from = rad * (ArmGeometry.LABEL / ArmGeometry.VINYL) * 1.12f
                val count = 58
                val dark = style == RecordStyle.BLACK
                onDrawBehind {
                    for (i in 0 until count) {
                        val gr = from + (rad * 0.965f - from) * i / (count - 1)
                        val gap = i % 14 == 9
                        drawCircle(
                            if (dark && !gap) Color.White.copy(alpha = if (i % 2 == 0) 0.075f else 0.03f) else Color.Black.copy(alpha = if (gap) 0.42f else if (i % 2 == 0) 0.13f else 0.05f),
                            gr, o, style = Stroke(if (gap) rad * 0.008f else rad * 0.0035f)
                        )
                    }
                }
            })
            if (style != RecordStyle.PICTURE) Box(
                Modifier.size(label * 2).clip(CircleShape).drawBehind {
                    drawCircle(Brush.linearGradient(listOf(c1, c2)))
                }
            ) { if (art != null) Image(art, "Album cover", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Box(Modifier.size(if (style == RecordStyle.PICTURE) r * 2 else label * 2).artSpot(spot, round = true))
        // Light stays still while the record turns underneath
        Box(Modifier.fillMaxSize().drawWithCache {
            val rad = size.minDimension / 2
            val o = Offset(rad, rad)
            val a = if (style == RecordStyle.BLACK) 0.26f else 0.34f
            val sheen = Brush.sweepGradient(
                0f to Color.Transparent, 0.06f to Color.Transparent, 0.125f to Color.White.copy(alpha = a), 0.19f to Color.Transparent,
                0.54f to Color.Transparent, 0.625f to Color.White.copy(alpha = a * 0.8f), 0.70f to Color.Transparent, 1f to Color.Transparent, center = o
            )
            val ringW = rad * (1 - ArmGeometry.LABEL / ArmGeometry.VINYL)
            onDrawBehind {
                rotate(200f, o) { drawCircle(sheen, rad - ringW / 2, o, style = Stroke(ringW * 0.98f)) }
                drawCircle(Color.White.copy(alpha = 0.22f), rad * 0.994f, o, style = Stroke(rad * 0.006f))
                drawCircle(Color.Black.copy(alpha = 0.30f), rad * ArmGeometry.LABEL / ArmGeometry.VINYL, o, style = Stroke(rad * 0.01f))
                val pin = rad * 0.028f
                drawCircle(Color.Black.copy(alpha = 0.5f), pin * 1.35f, o + Offset(pin * 0.3f, pin * 0.6f))
                drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF8A9099), Color(0xFF3C4047)), o - Offset(pin * 0.35f, pin * 0.35f), pin * 1.5f), pin, o)
            }
        })
    }
}

internal fun DrawScope.drawArm(design: TurntableDesign, angle: Float, playing: Boolean, lifted: Boolean) {
    val w = size.width
    val p = ArmGeometry.pivot * w
    val len = ArmGeometry.ARM * w
    val curved = design == TurntableDesign.WALNUT || design == TurntableDesign.CLUB
    val dark = design == TurntableDesign.MIDNIGHT
    val tube = when (design) {
        TurntableDesign.MIDNIGHT -> listOf(Color(0xFF16171A), Color(0xFF6B7079), Color(0xFF24262A))
        TurntableDesign.SUITCASE -> listOf(Color(0xFFA9792C), Color(0xFFFFE6AE), Color(0xFFB98A3C))
        else -> listOf(Color(0xFF7D838C), Color(0xFFFFFFFF), Color(0xFF8F959E))
    }
    val shell = when (design) {
        TurntableDesign.STUDIO -> Color(0xFFEE6A1F)
        TurntableDesign.SUITCASE -> Color(0xFF2B2D30)
        TurntableDesign.CLUB, TurntableDesign.WALNUT -> Color(0xFF1C1E22)
        TurntableDesign.MIDNIGHT -> Color(0xFF2E3138)
    }

    // Bearing base
    val b = w * 0.078f
    drawCircle(Color.Black.copy(alpha = 0.38f), b * 1.06f, p + Offset(0f, w * 0.010f))
    drawCircle(Brush.sweepGradient(if (dark) listOf(Color(0xFF2A2C31), Color(0xFF5A5F68), Color(0xFF1C1E22), Color(0xFF43474F), Color(0xFF2A2C31)) else listOf(Color(0xFFA5AAB2), Color.White, Color(0xFF8B9199), Color(0xFFE3E6EA), Color(0xFFA5AAB2)), p), b, p)
    drawCircle(Color.Black.copy(alpha = 0.28f), b, p, style = Stroke(w * 0.0025f))
    drawCircle(if (dark) Color(0xFF17181B) else Color(0xFFC4C8CE), b * 0.66f, p)

    fun line(shift: Offset) = Path().apply {
        val x = p.x + shift.x
        val y = p.y + shift.y
        moveTo(x, y - w * 0.075f)
        if (curved) {
            lineTo(x, y + len * 0.12f)
            cubicTo(x, y + len * 0.42f, x + w * 0.055f, y + len * 0.45f, x + w * 0.038f, y + len * 0.70f)
            quadraticTo(x + w * 0.030f, y + len * 0.80f, x + w * 0.008f, y + len * 0.88f)
        } else lineTo(x, y + len * 0.88f)
    }

    val drop = if (lifted) 0.026f else 0.012f
    rotate(angle, p) {
        drawPath(line(Offset(-w * drop * 0.4f, w * drop)), Color.Black.copy(alpha = 0.30f), style = Stroke(w * 0.020f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(line(Offset.Zero), tube[0], style = Stroke(w * 0.019f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(line(Offset.Zero), tube[2], style = Stroke(w * 0.014f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(line(Offset(-w * 0.0025f, 0f)), tube[1], style = Stroke(w * 0.0055f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Counterweight
        val cw = Size(w * 0.062f, w * 0.058f)
        val ct = Offset(p.x - cw.width / 2, p.y - w * 0.118f)
        drawRoundRect(
            Brush.horizontalGradient(if (dark) listOf(Color(0xFF101114), Color(0xFF666B74), Color(0xFF17181B)) else listOf(Color(0xFF767C85), Color.White, Color(0xFF7D838C)), ct.x, ct.x + cw.width),
            ct, cw, CornerRadius(w * 0.008f)
        )
        for (i in 1..3) drawLine(Color.Black.copy(alpha = 0.22f), Offset(ct.x, ct.y + cw.height * i / 4), Offset(ct.x + cw.width, ct.y + cw.height * i / 4), w * 0.002f)

        // Pivot cap
        drawCircle(Brush.radialGradient(listOf(tube[1], tube[2], tube[0]), p - Offset(w * 0.008f, w * 0.008f), w * 0.040f), w * 0.031f, p)

        // Headshell, turned in line with the groove; needle is exactly at ARM length
        val tip = Offset(p.x, p.y + len)
        rotate(20f, tip) {
            val s = Size(w * 0.050f, w * 0.098f)
            val at = Offset(tip.x - s.width / 2, tip.y - s.height * 0.86f)
            drawRoundRect(Color.Black.copy(alpha = 0.34f), at + Offset(-w * drop * 0.4f, w * drop), s, CornerRadius(w * 0.009f))
            drawRoundRect(Brush.verticalGradient(listOf(shell.lighter(0.22f), shell, shell.darker(0.25f)), at.y, at.y + s.height), at, s, CornerRadius(w * 0.009f))
            drawRoundRect(Color.White.copy(alpha = 0.28f), at, s, CornerRadius(w * 0.009f), Stroke(w * 0.002f))
            for (dx in listOf(0.3f, 0.7f)) drawCircle(Color.White.copy(alpha = 0.55f), w * 0.0038f, at + Offset(s.width * dx, s.height * 0.32f))
            drawPath(Path().apply {
                moveTo(at.x + s.width, at.y + s.height * 0.45f)
                quadraticTo(at.x + s.width + w * 0.030f, at.y + s.height * 0.50f, at.x + s.width + w * 0.034f, at.y + s.height * 0.78f)
            }, tube[1], style = Stroke(w * 0.006f, cap = StrokeCap.Round))
        }
        if (playing || lifted) drawCircle(design.accent.copy(alpha = 0.40f), w * 0.013f, tip)
        drawCircle(if (playing) design.accent else Color(0xFF8A9099), w * 0.005f, tip)
    }
}

/** The sleeve of the record that is on, with a record half out of it: takes it off and brings the others. */
@Composable
private fun ChangeRecord(design: TurntableDesign, art: ImageBitmap?, tint: Color, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val out by animateFloatAsState(if (down) 1f else 0f, spring(0.7f, 500f), label = "out")
    Row(
        Modifier
            .height(44.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Change record" }
            .clickable(source, null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(width = 52.dp, height = 34.dp).drawBehind {
            val side = size.height
            val c = Offset(side * (1.02f + 0.12f * out), side / 2)
            drawCircle(Color(0xFF101114), side * 0.46f, c)
            for (r in listOf(0.40f, 0.34f, 0.28f)) drawCircle(Color.White.copy(alpha = 0.16f), side * r, c, style = Stroke(0.6.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.38f), side * 0.455f, c, style = Stroke(0.8.dp.toPx()))
            drawCircle(tint, side * 0.17f, c)
            drawCircle(Color(0xFF101114), side * 0.03f, c)
            drawRect(Color.Black.copy(alpha = 0.35f), Offset(1.dp.toPx(), 1.5.dp.toPx()), Size(side, side))
            if (art != null) {
                val cut = minOf(art.width, art.height)
                drawImage(art, IntOffset((art.width - cut) / 2, (art.height - cut) / 2), IntSize(cut, cut), dstSize = IntSize(side.toInt(), side.toInt()), filterQuality = FilterQuality.Medium)
            } else drawRect(Brush.linearGradient(listOf(tint.lighter(0.1f), tint.darker(0.3f))), size = Size(side, side))
            drawRect(Color.White.copy(alpha = 0.30f), size = Size(side, side), style = Stroke(0.7.dp.toPx()))
        })
        Text("Change record", color = design.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
