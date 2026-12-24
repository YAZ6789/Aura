package com.aura.foldmusic.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ComposeShader
import android.graphics.Matrix
import android.graphics.PorterDuff
import android.graphics.Shader
import android.graphics.Shader.TileMode
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.ShelfTab
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.HeardMonth
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.ShelfPick
import com.aura.foldmusic.services.SpotifyLibrary
import com.aura.foldmusic.services.SpotifyLibraryState
import com.aura.foldmusic.ui.components.AuraAsyncImage
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.ui.components.GlassCircleButton
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.screens.decks.SleeveBack
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Ink = Color(0xFFF6F2EA)
private val InkSoft = Color(0xFFBDB7AC)
private const val NOW = "now"
private const val MONTH = "aura:stats"

/** One sleeve on the shelf. The first one is the song that's on, with its cover straight from the player. */
internal data class Sleeve(val key: String, val title: String, val subtitle: String, val artworkUrl: String? = null, val art: Bitmap? = null) {
    val isNow get() = key == NOW
}

internal fun sleeves(state: AuraUiState, library: SpotifyLibraryState, playlists: Boolean, month: Sleeve? = null): List<Sleeve> = buildList {
    state.currentTrack?.let { add(Sleeve(NOW, it.title, it.artist, it.remoteArtworkUrl, state.currentArtwork)) }
    if (playlists && library.isLoggedIn) add(Sleeve(SpotifyLibrary.LIKED, "Liked Songs", "Everything you've hearted"))
    if (playlists && month != null) add(month)
    (if (playlists) library.playlists else library.albums).forEach { c: LibraryCollection -> add(Sleeve(c.uri, c.title, c.subtitle, c.artworkUrl)) }
}

/** Spotify lists the same cover in a larger size under a sister address. */
internal fun sharper(url: String?): String? = url?.let {
    when {
        "/ab67616d00001e02" in it -> it.replace("/ab67616d00001e02", "/ab67616d0000b273")
        "/ab67616100005174" in it -> it.replace("/ab67616100005174", "/ab6761610000e5eb") // artists have their own numbers
        "mosaic.scdn.co/300/" in it -> it.replace("mosaic.scdn.co/300/", "mosaic.scdn.co/640/")
        else -> null
    }
}

/**
 * Your covers, side by side, over the inner record player. They come out of the [sleeve] its record was put into and go
 * back into it, [come] says how far, and then [onGone] puts a record on. Pick one and either close the phone or press play.
 */
@Composable
internal fun CoversView(open: Boolean, come: Animatable<Float, AnimationVector1D>, controller: AuraController, sleeve: () -> Rect?, onGone: () -> Unit) {
    val gone by rememberUpdatedState(onGone)
    LaunchedEffect(open) {
        if (open) come.animateTo(1f, spring(0.84f, 150f))
        else if (come.value > 0f) { come.animateTo(0f, tween(360, easing = FastOutSlowInEasing)); gone() }
    }
    val there by remember { derivedStateOf { come.value > 0f } }
    if (!open && !there) return

    val now by controller.calmState.collectAsState()
    // On their way back they stay as they were, although another record may be on already
    val last = remember { arrayOf(now) }
    if (open) last[0] = now
    val state = if (open) now else last[0].copy(picked = null)
    val library by controller.spotify.state.collectAsState()
    val heard by controller.stats.month.collectAsState()
    val front = rememberMonthSleeve(heard, controller)
    val month = remember(front) { front?.let { Sleeve(MONTH, "Your ${heard.short}", "${HeardMonth.words(heard.seconds)} of music", art = it) } }

    val haptics = controller.haptics
    val on = state.glowSettings.hapticControls
    val tab = state.glowSettings.shelf
    val playlists = tab == ShelfTab.PLAYLISTS
    val covers = remember(state.currentTrack, state.currentArtwork, library.playlists, library.albums, library.isLoggedIn, playlists, month) { sleeves(state, library, playlists, month) }
    val motion = remember(playlists) { ShelfMotion { come.value } }
    motion.count = covers.size
    val picked = state.picked
    /** The sleeve that was turned over for its songs. */
    var turned by remember { mutableStateOf<Sleeve?>(null) }
    var facing by remember { mutableStateOf(false) }

    val seen = LocalSeen.current
    BackHandler(open && seen) { if (facing) facing = false else if (picked != null) controller.pick(null) else controller.closeShelf() }

    fun click(action: () -> Unit): () -> Unit = { haptics.mechanicalClick(on); action() }
    // Fades in once the covers are on their way
    val late = Modifier.graphicsLayer { alpha = (come.value * 2.5f - 1.5f).coerceIn(0f, 1f) }

    Box(Modifier.fillMaxSize().then(if (open) Modifier else Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } })) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = (come.value * 1.6f).coerceIn(0f, 1f) }.background(Color(0xFF0D0C0B))) {
            if (tab == ShelfTab.TAPES) TapeShelf(controller, state) else Room(covers, motion)
        }

        if (tab != ShelfTab.TAPES) BoxWithConstraints(Modifier.fillMaxSize()) {
            val side = minOf(maxHeight * 0.47f, maxWidth * 0.42f)
            val top = (maxHeight - side) * 0.40f
            if (covers.isNotEmpty()) key(playlists) {
                Carousel(
                    covers, motion, side, top, picked?.uri,
                    Modifier.graphicsLayer {
                        // The cover in front lies exactly on the sleeve at first
                        val from = sleeve() ?: return@graphicsLayer
                        val t = come.value
                        val middle = Offset(size.width / 2, (top + side / 2).toPx())
                        val k = lerp(from.width / side.toPx(), 1f, t)
                        scaleX = k
                        scaleY = k
                        transformOrigin = TransformOrigin(0.5f, middle.y / size.height)
                        translationX = (from.center.x - middle.x) * (1 - t)
                        translationY = (from.center.y - middle.y) * (1 - t)
                    },
                    onTick = { speed -> haptics.clickWheelTick(on, speed) },
                    onEnd = { haptics.menuBoundaryBump(on) },
                    onLeave = { if (picked != null) controller.pick(null) },
                    onTap = { s ->
                        if (s.isNow) { haptics.mechanicalClick(on); controller.closeShelf() }
                        else if (s.key == MONTH) { haptics.mechanicalClick(on); controller.showStats(true) }
                        else if (picked?.uri == s.key) { haptics.buttonReleaseTick(on); controller.pick(null) }
                        else { haptics.deckSwitchThump(on); controller.pick(ShelfPick(s.key, s.title, s.subtitle, s.artworkUrl)) }
                    }
                )
            }

            Column(
                late.align(Alignment.TopCenter).offset(y = top + side + 34.dp).fillMaxWidth().padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (covers.isNotEmpty()) Words(
                    covers, motion, picked?.uri, state.isPlaying, onNow = click(controller::closeShelf), onPlay = click { controller.playPicked(closing = false) },
                    onSongs = { s -> haptics.mechanicalClick(on); controller.spotify.loadTracks(s.key); turned = s; facing = true }
                )
                val empty = if (playlists) library.playlists.isEmpty() else library.albums.isEmpty()
                if (empty && !library.isLoggedIn) {
                    Spacer(Modifier.height(if (covers.isEmpty()) 0.dp else 14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Your albums show up here once Spotify is connected.", color = InkSoft, fontSize = 15.sp)
                        Pill("Connect", onClick = click { controller.openSettings(SettingsCategory.MUSIC) })
                    }
                } else if (empty) Text(
                    when {
                        library.isLoading -> "Getting your ${if (playlists) "playlists" else "albums"}"
                        playlists -> "No playlists in your Spotify yet"
                        else -> "No albums saved in Spotify yet. Your playlists are next door."
                    }, Modifier.padding(top = 14.dp), color = InkSoft, fontSize = 15.sp
                )
            }

            val large = minOf(maxWidth, maxHeight) - 72.dp
            val lower = side / 2 + top - maxHeight / 2 // how far the row is from the middle
            turned?.let { s ->
                val dim by animateFloatAsState(if (facing) 0.60f else 0f, tween(300), label = "dim")
                val density = LocalDensity.current
                Box(late.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = dim) }.clickable(remember { MutableInteractionSource() }, null, enabled = facing) { facing = false })
                    key(s.key) {
                        SleeveBack(
                            // Its record is half out, so it stands a little to the left
                            s, library, facing, with(density) { Offset(-(side * 0.25f).toPx(), lower.toPx()) }, side / large, large, Modifier.align(Alignment.Center),
                            onPlay = { song -> haptics.mechanicalClick(on); facing = false; controller.playFromLibrary(s.key, song?.uri) }, onGone = { turned = null }
                        )
                    }
                }
            }
        }

        // The only choices on the screen: what stands on the shelf, and back to the record player
        Box(late.fillMaxWidth().statusBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ShelfTab.entries.forEach { t ->
                    Tab(t.title, t == tab) { if (t != tab) { haptics.faderDetent(on); controller.pick(null); controller.updateGlowSettings { it.copy(shelfTab = t, shelfShowsPlaylists = t == ShelfTab.PLAYLISTS) } } }
                }
            }
            GlassCircleButton(AuraIcons.Close.vector, "Put the record back", 48.dp, 20.dp, onClick = click(controller::closeShelf), modifier = Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun Tab(label: String, on: Boolean, onClick: () -> Unit) {
    val ink by animateColorAsState(if (on) Ink else Ink.copy(alpha = 0.50f), tween(220), label = "tab")
    Text(
        label, color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab, onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp)
    )
}

@Composable
private fun Pill(label: String, filled: Boolean = false, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) 0.95f else 1f, spring(0.6f, 700f), label = "press")
    Text(
        label, color = if (filled) Color(0xFF14120F) else Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(if (filled) Ink else Color.White.copy(alpha = 0.14f))
            .clickable(touch, null, role = Role.Button, onClick = onClick).padding(horizontal = 24.dp, vertical = 13.dp)
    )
}

/** Where the shelf is. Read while drawing, so sliding it along rebuilds nothing. At a [spread] of 0 all covers lie behind the one in front. */
@Stable
internal class ShelfMotion(val spread: () -> Float = { 1f }) {
    var position by mutableFloatStateOf(0f)
    var count by mutableIntStateOf(0)
    var speed = 0f
    val last get() = (count - 1).coerceAtLeast(0).toFloat()
    val centre by derivedStateOf { position.roundToInt().coerceIn(0, last.toInt()) }
    /** The cover it comes to rest on; follows once the shelf has slowed down. */
    var settled by mutableIntStateOf(0)
    private var gliding: Job? = null

    fun stop() { gliding?.cancel() }

    /** Waits until it has come to rest. */
    suspend fun rest() { gliding?.join() }

    fun drag(steps: Float) {
        val beyond = (position <= 0f && steps < 0) || (position >= last && steps > 0)
        position = (position + steps * (if (beyond) 0.3f else 1f)).coerceIn(-0.4f, last + 0.4f) // harder to pull past either end
    }

    fun glide(scope: CoroutineScope, to: Int, velocity: Float = 0f) {
        stop()
        val target = to.coerceIn(0, last.toInt()).toFloat()
        val far = abs(target - position) > 2.5f
        gliding = scope.launch {
            // A long throw rolls out slowly, a short one clicks into place
            animate(position, target, velocity, spring(if (far) 1f else 0.88f, if (far) 38f else 210f, 0.0008f)) { v, s -> position = v; speed = s }
            speed = 0f
        }
    }
}

/** The room takes on the color of the cover in front: a tiny softened copy, stretched, instead of blurring the whole screen. */
@Composable
private fun Room(covers: List<Sleeve>, motion: ShelfMotion) {
    val context = LocalContext.current
    var glow by remember { mutableStateOf<ImageBitmap?>(null) }
    val sleeve = covers.getOrNull(motion.settled.coerceAtMost(covers.lastIndex))
    LaunchedEffect(sleeve?.art ?: sleeve?.artworkUrl) {
        val art = sleeve?.art?.takeIf { !it.isRecycled } ?: sleeve?.artworkUrl?.let { AuraImageCache.load(context, it) }
        // Next to a cover without a picture the room keeps the color it had
        if (art != null) withContext(Dispatchers.Default) { runCatching { softened(art).asImageBitmap() }.getOrNull() }?.let { glow = it }
    }
    Crossfade(glow, animationSpec = tween(800), label = "room") { g ->
        Canvas(Modifier.fillMaxSize()) {
            if (g != null) {
                val s = max(size.width, size.height)
                drawImage(
                    g, dstOffset = IntOffset(((size.width - s) / 2).toInt(), ((size.height - s) / 2).toInt()), dstSize = IntSize(s.toInt(), s.toInt()),
                    filterQuality = FilterQuality.High
                )
            }
        }
    }
    Canvas(Modifier.fillMaxSize()) { drawRect(Brush.verticalGradient(listOf(Color(0xB30D0C0B), Color(0x990D0C0B), Color(0xE60D0C0B)))) }
}

/** Shrinks a cover to 24 dots across and smooths them into each other. */
internal fun softened(art: Bitmap): Bitmap {
    val n = 24
    val small = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(art.copy(Bitmap.Config.ARGB_8888, false), n * 4, n * 4, true), n, n, true)
    var px = IntArray(n * n).also { small.getPixels(it, 0, n, 0, 0, n, n) }
    repeat(3) {
        val next = IntArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            var a = 0; var r = 0; var g = 0; var b = 0
            for (dy in -2..2) for (dx in -2..2) {
                val c = px[(y + dy).coerceIn(0, n - 1) * n + (x + dx).coerceIn(0, n - 1)]
                a++; r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255
            }
            next[y * n + x] = (255 shl 24) or (r / a shl 16) or (g / a shl 8) or (b / a)
        }
        px = next
    }
    return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
}

/** Title and next step of the cover in front. They fade as it leaves and come back with the next one. */
@Composable
private fun Words(covers: List<Sleeve>, motion: ShelfMotion, picked: String?, playing: Boolean, onNow: () -> Unit, onPlay: () -> Unit, onSongs: (Sleeve) -> Unit) {
    val s = covers.getOrNull(motion.centre.coerceAtMost(covers.lastIndex)) ?: return
    val near = Modifier.graphicsLayer { alpha = (1f - 1.7f * abs(motion.position - motion.centre)).coerceIn(0f, 1f) }
    Column(near.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(s.title, color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(s.subtitle, Modifier.padding(top = 3.dp), color = InkSoft, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(18.dp))
    val step = when { s.isNow -> 0; picked == s.key -> 2; else -> 1 }
    AnimatedContent(
        step, transitionSpec = { (fadeIn(tween(220)) + slideInVertically(spring(0.8f, 420f)) { it / 3 }) togetherWith fadeOut(tween(110)) }, label = "step"
    ) { now ->
        when (now) {
            0 -> Pill(if (playing) "Back to the music" else "Open the player", onClick = onNow)
            2 -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("Close the phone to play", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Pill("Songs") { onSongs(s) }
                Pill("Play here", filled = true, onClick = onPlay)
            }
            else -> Text(if (s.key == MONTH) "Tap to open it" else "Tap the cover to pick it", Modifier.padding(vertical = 13.dp), color = InkSoft, fontSize = 15.sp)
        }
    }
}

@Composable
private fun Carousel(
    covers: List<Sleeve>, motion: ShelfMotion, side: Dp, top: Dp, picked: String?, modifier: Modifier,
    onTick: (Float) -> Unit, onEnd: () -> Unit, onLeave: () -> Unit, onTap: (Sleeve) -> Unit
) {
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { side.toPx() } * 0.60f
    val tick by rememberUpdatedState(onTick)
    val leave by rememberUpdatedState(onLeave)
    val tapped by rememberUpdatedState(onTap)

    LaunchedEffect(Unit) { snapshotFlow { motion.centre }.drop(1).collect { tick((abs(motion.speed) / 14f).coerceIn(0f, 1f)); leave() } }
    LaunchedEffect(Unit) { snapshotFlow { motion.centre }.collectLatest { delay(140); motion.settled = it } }
    // A shorter list can leave the view past its end
    LaunchedEffect(covers.size) { if (motion.position > motion.last) { motion.stop(); motion.position = motion.last } }

    val drag = rememberDraggableState { d -> motion.drag(-d / step) }
    Box(
        modifier.fillMaxSize().draggable(drag, Orientation.Horizontal, onDragStarted = { motion.stop() }, onDragStopped = { v ->
            val speed = -v / step
            val target = (motion.position + speed * 0.30f).roundToInt()
            if (target < 0 || target > motion.last) onEnd()
            motion.glide(scope, target, speed)
        })
    ) {
        // Only the covers in sight exist, and they are swapped a few at a time instead of on every step
        val window by remember { derivedStateOf { (motion.centre / 3).let { (it * 3 - 7)..(it * 3 + 9) } } }
        for (i in window.first.coerceAtLeast(0)..window.last.coerceAtMost(covers.lastIndex)) key(covers[i].key) {
            CoverSlot(covers[i], i, motion, side, top, picked == covers[i].key) { if (i == motion.centre) tapped(covers[i]) else motion.glide(scope, i) }
        }
        if (covers.size > 12) Rail(
            { (motion.position / motion.last.coerceAtLeast(1f)).coerceIn(0f, 1f) },
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp),
            onMove = { r -> motion.stop(); motion.position = r * motion.last }, onEnd = { motion.glide(scope, motion.position.roundToInt()) }
        )
    }
}

/** One cover on the shelf. Where it stands is worked out while placing and drawing, never by building it again. */
@Composable
internal fun CoverSlot(s: Sleeve, i: Int, motion: ShelfMotion, side: Dp, top: Dp, picked: Boolean, onClick: (() -> Unit)?) {
    val out by animateFloatAsState(if (picked) 1f else 0f, spring(0.78f, 190f), label = "out")
    val tap by rememberUpdatedState(onClick)
    Box(
        Modifier.fillMaxWidth().wrapContentWidth().layout { m, c ->
            val p = m.measure(c)
            layout(p.width, p.height) {
                p.placeWithLayer(0, top.roundToPx(), 100f - abs(i - motion.centre)) {
                    val px = size.width
                    val d = i - motion.position
                    val t = d.coerceIn(-1f, 1f)
                    val spread = motion.spread()
                    translationX = (t * px * 0.80f + (d - t) * px * 0.36f) * spread - out * px * 0.25f
                    rotationY = -t * 54f * spread
                    cameraDistance = 13f
                    val z = 1f - 0.18f * abs(t)
                    scaleX = z
                    scaleY = z
                    transformOrigin = TransformOrigin(0.5f, 0.36f)
                    alpha = (6.2f - abs(d)).coerceIn(0f, 1f)
                }
            }
        }
    ) {
        if (picked || out > 0.002f) PulledRecord(s, side, Modifier.graphicsLayer { translationX = out * size.width * 0.50f; rotationZ = out * 70f })
        val near by remember { derivedStateOf { motion.settled == i } }
        CoverPicture(
            s, near, { out },
            Modifier.size(side, side * 1.16f).semantics { contentDescription = "${s.title}, ${s.subtitle}" }
                .then(if (onClick != null) Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { tap?.invoke() } else Modifier)
        )
    }
}

/** The cover and its faint reflection on the shelf, as two plain shapes the graphics chip can move around for free. */
@Composable
internal fun CoverPicture(s: Sleeve, sharp: Boolean, out: () -> Float, modifier: Modifier) {
    val context = LocalContext.current
    var art by remember(s.artworkUrl, s.art) { mutableStateOf(s.art?.takeIf { !it.isRecycled } ?: AuraImageCache.peek(s.artworkUrl)) }
    LaunchedEffect(s.artworkUrl, s.art, sharp) {
        if (art == null && !s.artworkUrl.isNullOrBlank()) art = AuraImageCache.load(context, s.artworkUrl)
        val large = if (sharp && s.art == null) sharper(s.artworkUrl) else null
        if (large != null) AuraImageCache.load(context, large)?.let { art = it }
    }
    val liked = s.key == SpotifyLibrary.LIKED
    Box(modifier) {
        val picture = art
        Box(Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val corner = CornerRadius(5.dp.toPx())
            val face: Shader = if (picture != null) coverShader(picture, w) else {
                val hue = ((s.title.hashCode() % 360) + 360) % 360f
                val colors = if (liked) listOf(Color(0xFF4B3FD8), Color(0xFFB9D7CB)) else listOf(Color.hsv(hue, 0.34f, 0.62f), Color.hsv((hue + 28) % 360f, 0.50f, 0.34f))
                LinearGradientShader(Offset.Zero, Offset(w, w), colors)
            }
            val front = ShaderBrush(face)
            // The same picture upside down, fading away: worked out by the shader, so it needs no layer of its own
            val fade = LinearGradientShader(Offset(0f, w), Offset(0f, 0.84f * w), listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent))
            val mirror = ShaderBrush(ComposeShader(face, fade, PorterDuff.Mode.DST_IN))
            val rim = Stroke(1.dp.toPx())
            onDrawBehind {
                drawRoundRect(front, size = Size(w, w), cornerRadius = corner)
                drawRoundRect(Color.White.copy(alpha = 0.13f), size = Size(w, w), cornerRadius = corner, style = rim)
                val a = 1f - out()
                if (a > 0.01f) scale(1f, -1f, Offset(w / 2, w)) { drawRect(mirror, Offset(0f, 0.84f * w), Size(w, 0.16f * w), alpha = a) }
            }
        })
        if (picture == null) Icon((if (liked) AuraIcons.HeartFilled else AuraIcons.Music).vector, null, Modifier.align(Alignment.TopCenter).fillMaxWidth().aspectRatio(1f).padding(80.dp), tint = Color.White.copy(alpha = 0.85f))
    }
}

/** Fills a square of [side] pixels with the middle of the picture. */
private fun coverShader(art: Bitmap, side: Float): Shader = BitmapShader(art, TileMode.CLAMP, TileMode.CLAMP).apply {
    val k = side / minOf(art.width, art.height)
    setLocalMatrix(Matrix().apply { setScale(k, k); postTranslate((side - art.width * k) / 2, (side - art.height * k) / 2) })
    filterMode = BitmapShader.FILTER_MODE_LINEAR
}

/** A thin line for crossing a long shelf quickly. */
@Composable
private fun Rail(at: () -> Float, modifier: Modifier, onMove: (Float) -> Unit, onEnd: () -> Unit) {
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    Canvas(modifier.size(300.dp, 40.dp).semantics { contentDescription = "Move along the shelf" }.pointerInput(Unit) {
        awaitEachGesture {
            val first = awaitFirstDown()
            fun ratio(x: Float) = (x / size.width).coerceIn(0f, 1f)
            first.consume()
            move(ratio(first.position.x))
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                if (!c.pressed) break
                c.consume()
                move(ratio(c.position.x))
            }
            end()
        }
    }) {
        val h = 4.dp.toPx()
        val y = (size.height - h) / 2
        val w = 44.dp.toPx()
        drawRoundRect(Color.White.copy(alpha = 0.16f), Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
        drawRoundRect(Ink.copy(alpha = 0.85f), Offset((size.width - w) * at(), y), Size(w, h), CornerRadius(h / 2))
    }
}

@Composable
private fun RecordLabel(s: Sleeve, modifier: Modifier) {
    val art = s.art?.takeIf { !it.isRecycled }
    if (art != null) Image(remember(art) { art.asImageBitmap() }, null, modifier, contentScale = ContentScale.Crop)
    else AuraAsyncImage(s.artworkUrl, null, modifier = modifier.background(Color(0xFF4B3FD8)))
}

/** The record, coming out of its sleeve. */
@Composable
internal fun PulledRecord(s: Sleeve, side: Dp, modifier: Modifier) {
    Box(modifier.size(side).padding(side * 0.025f), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().drawWithCache {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension / 2
            val black = Brush.radialGradient(listOf(Color(0xFF1C1D21), Color(0xFF0A0B0C)), c, r)
            val shine = Brush.sweepGradient(
                0f to Color.Transparent, 0.10f to Color.White.copy(alpha = 0.17f), 0.20f to Color.Transparent,
                0.50f to Color.Transparent, 0.60f to Color.White.copy(alpha = 0.13f), 0.70f to Color.Transparent, 1f to Color.Transparent, center = c
            )
            onDrawBehind {
                drawCircle(black, r, c)
                for (i in 0 until 26) drawCircle(Color.White.copy(alpha = if (i % 6 == 0) 0.085f else 0.035f), r * (0.42f + i * 0.0215f), c, style = Stroke(1f))
                drawCircle(shine, r, c)
                drawCircle(Color.White.copy(alpha = 0.14f), r - 0.5f, c, style = Stroke(1.dp.toPx()))
            }
        })
        RecordLabel(s, Modifier.size(side * 0.34f).clip(CircleShape))
        Box(Modifier.size(side * 0.025f).clip(CircleShape).background(Color(0xFF0D0C0B)))
    }
}
