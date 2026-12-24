package com.aura.foldmusic.ui.screens.decks

import android.graphics.Bitmap
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.SpotifyLibraryState
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.screens.CoverPicture
import com.aura.foldmusic.ui.screens.CoverSlot
import com.aura.foldmusic.ui.screens.ShelfMotion
import com.aura.foldmusic.ui.screens.Sleeve
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Where the record is: on the platter, in the hand, or in its sleeve. */
internal enum class RecordPlace { PLATTER, HAND, SLEEVE }

/** Carries the record between the platter and the sleeves. The music doesn't notice until another record lands. */
@Stable
internal class RecordSwap(private val scope: CoroutineScope) {
    var place by mutableStateOf(RecordPlace.PLATTER)
        private set
    /** True while the sleeves are out. */
    var open by mutableStateOf(false)
        private set
    /** Pixels from the spindle, and size compared with lying on the platter. */
    var shift by mutableStateOf(Offset.Zero)
        private set
    var scale by mutableFloatStateOf(1f)
        private set
    /** The record on its way over, and its cover; null is the one that's on. */
    var visitor by mutableStateOf<Sleeve?>(null)
        private set
    var art by mutableStateOf<Bitmap?>(null)
    /** True while a record looks out of the front sleeve by itself. */
    var isPeeking = false
        private set

    var stage: LayoutCoordinates? = null
    /** The middle of the front sleeve, seen from the spindle, and how large a record in it is. */
    var sleeve by mutableStateOf<Offset?>(null)
    var sleeveScale by mutableFloatStateOf(0.4f)
    /** That sleeve itself, on the inner screen. */
    var cover: LayoutCoordinates? = null
    private var moving: Job? = null

    private fun travel(to: () -> Offset, size: () -> Float, damping: Float = 0.86f, stiffness: Float = 210f, wait: Long = 0, then: () -> Unit) {
        moving?.cancel()
        isPeeking = false
        val from = shift
        val start = scale
        moving = scope.launch {
            delay(wait)
            animate(0f, 1f, animationSpec = spring(damping, stiffness, 0.002f)) { t, _ ->
                shift = lerp(from, to(), t)
                scale = lerp(start, size(), t)
            }
            then()
        }
    }

    /** The arm swings clear first; only then does the record come up. */
    fun lift() {
        val wait = if (place == RecordPlace.PLATTER) ARM_CLEAR_MS else 0
        open = true
        place = RecordPlace.HAND
        travel({ Offset.Zero }, { 1.07f }, wait = wait) {}
    }

    fun carry(by: Offset) {
        moving?.cancel()
        shift += by
        val way = sleeve ?: Offset(0f, 1f)
        val near = (shift.x * way.x + shift.y * way.y) / way.getDistanceSquared().coerceAtLeast(1f)
        scale += (lerp(1.07f, sleeveScale, near.coerceIn(0f, 1f) * 0.6f) - scale) * 0.2f
    }

    /** Slides it into the sleeve in front. */
    fun tuck(then: () -> Unit = {}) {
        val wait = if (place == RecordPlace.PLATTER) ARM_CLEAR_MS else 0
        open = true
        place = RecordPlace.HAND
        val here = shift
        travel({ sleeve ?: here }, { sleeveScale }, damping = 1f, wait = wait) { place = RecordPlace.SLEEVE; visitor = null; art = null; then() }
    }

    /** Takes the record out of the front sleeve; [from] is null for the one that was playing. */
    fun pull(from: Sleeve?, cover: Bitmap? = null) {
        moving?.cancel()
        isPeeking = false
        // One that already looks out goes on from there
        if (place != RecordPlace.HAND || visitor?.key != from?.key) {
            shift = sleeve ?: Offset.Zero
            scale = sleeveScale
            art = cover
        }
        visitor = from
        place = RecordPlace.HAND
    }

    /** The record in the front sleeve comes up a little way by itself, a sign that it is about to be put on. */
    fun peek(from: Sleeve, cover: Bitmap?) {
        pull(from, cover)
        val up = (stage?.size?.width ?: 0) * ArmGeometry.VINYL * sleeveScale
        travel({ (sleeve ?: Offset.Zero) - Offset(0f, up) }, { sleeveScale }, damping = 1f, stiffness = 90f) {}
        isPeeking = true
    }

    /** Puts the record that's on away at [at] and brings [to] from there, a record of [size] there. [there] is halfway, [then] once it is on. */
    fun change(to: Sleeve, cover: Bitmap?, at: Offset, size: Float, there: () -> Unit, then: () -> Unit) {
        val wait = if (place == RecordPlace.PLATTER) ARM_CLEAR_MS else 0
        place = RecordPlace.HAND
        travel({ at }, { size }, damping = 1f, stiffness = 160f, wait = wait) {
            visitor = to
            art = cover
            there()
            land(then)
        }
    }

    /** Puts the record in the hand on the platter; when none is, the one that was on comes back out of its sleeve. */
    fun land(then: () -> Unit) {
        if (place == RecordPlace.SLEEVE || isPeeking) pull(null)
        travel({ Offset.Zero }, { 1f }, stiffness = 130f) {
            place = RecordPlace.PLATTER
            open = false
            visitor = null
            art = null
            then()
        }
    }

    fun isOver(width: Float) = shift.getDistance() < width * 0.34f
}

/**
 * The sleeves, in place of the buttons. Flick through them, and the record of the one they come to rest on goes on by
 * itself; tap one to have it at once, pull its record up by hand, or turn it over for its songs.
 */
@Composable
internal fun RecordCrate(
    design: TurntableDesign, covers: List<Sleeve>, library: SpotifyLibraryState, playlists: Boolean, swap: RecordSwap, motion: ShelfMotion, stageWidth: Dp, modifier: Modifier,
    onTab: (Boolean) -> Unit, onTick: (Float) -> Unit, onPull: (Sleeve) -> Unit, onPeek: (Sleeve) -> Unit, onRelease: (Sleeve) -> Unit, onTap: (Sleeve) -> Unit,
    onTurn: (Sleeve) -> Unit, onConnect: () -> Unit, onClose: () -> Unit
) {
    var flicked by remember { mutableStateOf(false) }
    val all by rememberUpdatedState(covers)
    val peek by rememberUpdatedState(onPeek)
    val choose by rememberUpdatedState(onTap)
    LaunchedEffect(flicked) {
        if (!flicked) return@LaunchedEffect
        motion.rest()
        delay(REST_MS)
        val s = all.getOrNull(motion.centre)
        if (s != null && !s.isNow && swap.place == RecordPlace.SLEEVE) {
            peek(s)
            delay(PEEK_MS)
            if (swap.isPeeking) choose(s)
        }
        flicked = false
    }
    // Any touch in here means that somebody is still looking
    Column(modifier.pointerInput(swap) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            flicked = false
            if (swap.isPeeking) swap.tuck()
        }
    }) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            CrateTab(design, "Albums", !playlists) { onTab(false) }
            CrateTab(design, "Playlists", playlists) { onTab(true) }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(AuraIcons.Close.vector, "Put the record back", Modifier.size(18.dp), tint = design.ink)
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val side = min(maxHeight - 6.dp, maxWidth * 0.74f)
            val top = (maxHeight - side) / 2
            val density = LocalDensity.current
            swap.sleeveScale = side * 0.95f / (stageWidth * ArmGeometry.VINYL * 2)
            Sleeves(
                covers, motion, side, top,
                Modifier.onGloballyPositioned { me ->
                    val stage = swap.stage?.takeIf { it.isAttached } ?: return@onGloballyPositioned
                    val middle = Offset(me.size.width / 2f, with(density) { (top + side / 2).toPx() })
                    swap.sleeve = stage.localPositionOf(me, middle) - ArmGeometry.spindle * stage.size.width.toFloat()
                },
                onTick, onPull, swap::carry, onRelease, onTap, onFlick = { flicked = true }
            )
            if (covers.none { !it.isNow }) Text(
                when {
                    !library.isLoggedIn -> "Connect Spotify to see your records here"
                    library.isLoading -> "Getting your records"
                    playlists -> "No playlists in your Spotify yet"
                    else -> "No albums saved in Spotify yet. Your playlists are next door."
                },
                Modifier.align(if (covers.isEmpty()) Alignment.Center else Alignment.BottomCenter).clip(RoundedCornerShape(10.dp)).background(design.plinth.copy(alpha = 0.85f))
                    .clickable(enabled = !library.isLoggedIn, onClick = onConnect).padding(horizontal = 12.dp, vertical = 8.dp),
                color = design.ink, fontSize = 14.sp
            )
        }
        val front = covers.getOrNull(motion.centre.coerceAtMost(covers.lastIndex))
        Row(
            Modifier.fillMaxWidth().height(48.dp).graphicsLayer { alpha = (1f - 1.7f * abs(motion.position - motion.centre)).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(front?.title.orEmpty(), color = design.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (front?.isNow == true) "On now. Tap to put it back" else front?.subtitle.orEmpty(), color = design.inkSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (front != null && !front.isNow) Text(
                "Songs", color = design.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).background(design.ink.copy(alpha = 0.14f)).clickable(role = Role.Button) { onTurn(front) }.padding(horizontal = 16.dp, vertical = 9.dp)
            )
        }
    }
}

/** On the inner screen one sleeve is enough, that of the record in the hand: with the record in it, all the others come out of it. */
@Composable
internal fun RecordSleeve(design: TurntableDesign, now: Sleeve?, swap: RecordSwap, stageWidth: Dp, modifier: Modifier, onTuck: () -> Unit) {
    BoxWithConstraints(modifier, Alignment.Center) {
        val side = min(maxHeight - 96.dp, maxWidth * 0.86f)
        swap.sleeveScale = side * 0.95f / (stageWidth * ArmGeometry.VINYL * 2)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(side).onGloballyPositioned { me ->
                    swap.cover = me
                    val stage = swap.stage?.takeIf { it.isAttached } ?: return@onGloballyPositioned
                    swap.sleeve = stage.localPositionOf(me, Offset(me.size.width / 2f, me.size.height / 2f)) - ArmGeometry.spindle * stage.size.width.toFloat()
                }.clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Put the record in", role = Role.Button, onClick = onTuck).semantics { contentDescription = "The sleeve" }
            ) { CoverPicture(now ?: Sleeve("", "", ""), true, { 0f }, Modifier.requiredSize(side, side * 1.16f).offset(y = side * 0.08f)) }
            Spacer(Modifier.height(side * 0.16f))
            Text("Slide the record in to see your covers", color = design.inkSoft, fontSize = 15.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun CrateTab(design: TurntableDesign, label: String, on: Boolean, before: Dp = 0.dp, onClick: () -> Unit) {
    val strength by animateFloatAsState(if (on) 1f else 0.55f, label = "tab")
    Text(
        label, color = design.ink.copy(alpha = strength), fontSize = 15.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab, onClick = onClick).padding(start = before, end = if (before > 0.dp) before else 16.dp, top = 14.dp, bottom = 14.dp)
    )
}

@Composable
private fun Sleeves(
    covers: List<Sleeve>, motion: ShelfMotion, side: Dp, top: Dp, modifier: Modifier,
    onTick: (Float) -> Unit, onPull: (Sleeve) -> Unit, onCarry: (Offset) -> Unit, onRelease: (Sleeve) -> Unit, onTap: (Sleeve) -> Unit, onFlick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val all by rememberUpdatedState(covers)
    val tick by rememberUpdatedState(onTick)
    val pull by rememberUpdatedState(onPull)
    val carry by rememberUpdatedState(onCarry)
    val release by rememberUpdatedState(onRelease)
    val tap by rememberUpdatedState(onTap)
    val flick by rememberUpdatedState(onFlick)
    LaunchedEffect(motion) { snapshotFlow { motion.centre }.drop(1).collect { tick((abs(motion.speed) / 14f).coerceIn(0f, 1f)) } }
    LaunchedEffect(motion) { snapshotFlow { motion.centre }.collectLatest { delay(140); motion.settled = it } }
    LaunchedEffect(motion, covers.size) { if (motion.position > motion.last) { motion.stop(); motion.position = motion.last } }

    Box(
        modifier.fillMaxSize().semantics {
            contentDescription = "Record sleeves"
            onClick("Play") { all.getOrNull(motion.centre)?.let { tap(it) }; true }
        }.pointerInput(motion, side) {
            val step = side.toPx() * 0.60f
            var coming: Job? = null
            awaitEachGesture {
                val first = awaitFirstDown(requireUnconsumed = false)
                first.consume()
                coming?.cancel()
                motion.stop()
                val velocity = VelocityTracker()
                val fromMiddle = first.position.x - size.width / 2f
                var sliding = false
                var held: Sleeve? = null
                var dead = false
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                    if (!c.pressed) break
                    velocity.addPosition(c.uptimeMillis, c.position)
                    val way = c.position - first.position
                    if (!sliding && held == null && !dead && way.getDistance() > viewConfiguration.touchSlop) {
                        // Along the row slides it; up out of the front sleeve takes the record
                        val front = all.getOrNull(motion.centre)
                        when {
                            abs(way.x) > abs(way.y) -> sliding = true
                            way.y < 0 && front != null && abs(fromMiddle) < side.toPx() * 0.55f -> { held = front; pull(front) }
                            else -> dead = true
                        }
                    }
                    if (sliding) { motion.drag(-c.positionChange().x / step); c.consume() }
                    if (held != null) { carry(c.positionChange()); c.consume() }
                }
                val out = held
                when {
                    out != null -> release(out)
                    sliding -> {
                        val speed = -velocity.calculateVelocity().x / step
                        motion.glide(scope, (motion.position + speed * 0.30f).roundToInt(), speed)
                        flick()
                    }
                    dead -> motion.glide(scope, motion.centre)
                    abs(fromMiddle) < side.toPx() / 2 -> { motion.glide(scope, motion.centre); all.getOrNull(motion.centre)?.let { tap(it) } }
                    else -> {
                        // One of those beside it: it comes to the middle first
                        val steps = (1 + (abs(fromMiddle) / side.toPx() - 0.85f) / 0.36f).roundToInt().coerceAtLeast(1)
                        val there = (motion.centre + if (fromMiddle > 0) steps else -steps).coerceIn(0, motion.last.toInt())
                        motion.glide(scope, there)
                        coming = scope.launch { motion.rest(); if (motion.centre == there) all.getOrNull(there)?.let { tap(it) } }
                    }
                }
            }
        }
    ) {
        val window by remember(motion) { derivedStateOf { (motion.centre / 2).let { (it * 2 - 4)..(it * 2 + 5) } } }
        for (i in window.first.coerceAtLeast(0)..window.last.coerceAtMost(covers.lastIndex)) key(covers[i].key) {
            CoverSlot(covers[i], i, motion, side, top, picked = false, onClick = null)
        }
    }
}

/** The back of a sleeve with its songs printed on it. It turns over out of the row and back into it. */
@Composable
internal fun SleeveBack(
    s: Sleeve, library: SpotifyLibraryState, turned: Boolean, from: Offset, fromScale: Float, side: Dp, modifier: Modifier,
    onPlay: (LibraryTrack?) -> Unit, onGone: () -> Unit
) {
    var turn by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(turned) {
        animate(turn, if (turned) 1f else 0f, animationSpec = spring(0.86f, 150f, 0.002f)) { v, _ -> turn = v }
        if (!turned) onGone()
    }
    val back by remember { derivedStateOf { turn > 0.5f } }
    Box(
        modifier.size(side).graphicsLayer {
            translationX = from.x * (1 - turn)
            translationY = from.y * (1 - turn)
            val k = lerp(fromScale, 1f, turn)
            scaleX = k
            scaleY = k
            rotationY = if (turn > 0.5f) (1 - turn) * 180f else -turn * 180f
            cameraDistance = 16f
        }
    ) {
        if (!back) CoverPicture(s, true, { 1f }, Modifier.fillMaxSize())
        else {
            val songs = library.tracks[s.key].orEmpty()
            Column(
                Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Brush.verticalGradient(listOf(Color(0xFFF6F1E6), Color(0xFFE7DFCE))))
                    .clickable(remember { MutableInteractionSource() }, null) {}.padding(top = 20.dp)
            ) {
                Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.title, color = PRINT, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.subtitle, color = PRINT_SOFT, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Play all", color = Color(0xFFF6F1E6), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).background(PRINT).clickable(role = Role.Button) { onPlay(null) }.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
                Box(Modifier.padding(start = 22.dp, end = 22.dp, top = 14.dp).fillMaxWidth().height(1.dp).background(PRINT.copy(alpha = 0.22f)))
                if (songs.isEmpty()) Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(library.notes[s.key] ?: if (s.key in library.loading) "Reading the back of the sleeve" else "No songs in here yet", color = PRINT_SOFT, fontSize = 15.sp)
                } else LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(songs) { i, song ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPlay(song) }.padding(horizontal = 22.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${i + 1}", Modifier.width(30.dp), color = PRINT_SOFT, fontSize = 14.sp)
                            Text(song.title, Modifier.weight(1f), color = PRINT, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatPlaybackTime(song.duration), Modifier.padding(start = 12.dp), color = PRINT_SOFT, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

private const val ARM_CLEAR_MS = 260L
/** How long a sleeve has to rest in front after a flick, and how long its record then looks out. */
private const val REST_MS = 500L
private const val PEEK_MS = 650L
private val PRINT = Color(0xFF26221C)
private val PRINT_SOFT = Color(0xFF7A7264)
