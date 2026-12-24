package com.aura.foldmusic.ui.screens.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aura.foldmusic.models.LibraryLayout
import com.aura.foldmusic.services.LibraryCollection
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

// Albums, artists and playlists as covers

@Immutable
internal data class Cover(val key: String, val title: String, val subtitle: String, val artworkUrl: String?)

@Composable
internal fun CollectionArea(items: List<LibraryCollection>, layout: LibraryLayout, artists: Boolean, unfolded: Boolean, feel: Feel, onOpen: (String) -> Unit, modifier: Modifier) {
    val covers = remember(items) { items.map { Cover(it.uri, it.title, it.subtitle, it.artworkUrl) } }
    if (layout == LibraryLayout.GRID) return CoverGrid(covers, { i -> covers.getOrNull(i)?.let { onOpen(it.key) } }, unfolded, feel, modifier)
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(layout == LibraryLayout.FLOW, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                CoverFlow(covers, 0, feel, Modifier.fillMaxWidth().height((room * 0.55f).coerceIn(190.dp, 360.dp)), onSettle = { scope.launch { list.animateScrollToItem(it) } }) { i -> covers.getOrNull(i)?.let { onOpen(it.key) } }
            }
            Box(Modifier.weight(1f).ruled(60.dp)) {
                LazyColumn(Modifier.fillMaxSize().padding(end = 26.dp), list) {
                    itemsIndexed(items, key = { _, c -> c.uri }) { i, c ->
                        Row(
                            Modifier.fillMaxWidth().height(60.dp).background(LocalLook.current.run { if (i % 2 == 0) paper else stripe }).clickable(role = Role.Button) { onOpen(c.uri) }.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArt(c.artworkUrl, c.title, Modifier.size(46.dp).then(if (artists) Modifier.clip(CircleShape) else Modifier))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Cell(c.title, Ink, 16)
                                if (c.subtitle.isNotBlank()) Cell(c.subtitle, InkSoft, 13)
                            }
                            if (c.trackCount > 0) Text("${c.trackCount} ${if (c.trackCount == 1) "song" else "songs"}", Modifier.padding(end = 12.dp), InkSoft, fontSize = 13.sp)
                            GlyphIcon(Glyph.FORWARD, InkSoft.copy(alpha = 0.7f), Modifier.size(12.dp))
                        }
                    }
                }
                ScrollBar(list, items.size, { i -> items.getOrNull(i)?.let { letter(it.title) }.orEmpty() }, feel, Modifier.align(Alignment.CenterEnd))
            }
        }
    }
}

@Composable
internal fun CoverGrid(covers: List<Cover>, onOpen: (Int) -> Unit, unfolded: Boolean, feel: Feel, modifier: Modifier) {
    LazyVerticalGrid(
        GridCells.Adaptive(if (unfolded) 138.dp else 128.dp), modifier.fillMaxWidth().background(LocalLook.current.run { Brush.verticalGradient(listOf(paper, paperLow)) }),
        contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        itemsIndexed(covers, key = { _, c -> c.key }) { i, c ->
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
            Column(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clickable(source, null, role = Role.Button) { feel.tap(); onOpen(i) }) {
                CoverArt(c.artworkUrl, c.title, Modifier.fillMaxWidth().aspectRatio(1f).shadow(5.dp))
                Text(c.title, Modifier.padding(top = 8.dp).fillMaxWidth(), Ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left)
                Text(c.subtitle, Modifier.fillMaxWidth(), InkSoft, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left)
            }
        }
    }
}

@Composable
internal fun CoverFlow(covers: List<Cover>, start: Int, feel: Feel, modifier: Modifier, onSettle: (Int) -> Unit, onOpen: (Int) -> Unit) {
    if (covers.isEmpty()) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val position = remember(covers) { Animatable(start.coerceIn(covers.indices).toFloat()) }
    val centre by remember(covers) { derivedStateOf { position.value.roundToInt().coerceIn(covers.indices) } }
    val settle by rememberUpdatedState(onSettle)
    val last = covers.lastIndex.toFloat()
    val onShow by rememberUpdatedState(covers)

    fun glide(to: Int, velocity: Float = 0f) = scope.launch {
        position.animateTo(to.coerceIn(covers.indices).toFloat(), spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessLow), velocity)
        if (onShow === covers) settle(position.value.roundToInt()) // the row may have changed on the way
    }
    LaunchedEffect(covers) { snapshotFlow { centre }.distinctUntilChanged().drop(1).collect { feel.detent() } }

    BoxWithConstraints(
        modifier.background(Brush.verticalGradient(0f to Color(0xFF05060A), 0.62f to Color(0xFF12141B), 1f to Color(0xFF000000))).clipToBounds()
    ) {
        val s = minOf(maxHeight * 0.62f, maxWidth * 0.5f)
        val px = with(density) { s.toPx() }
        val top = maxHeight * 0.07f
        val step = px * 0.62f
        val drag = rememberDraggableState { d ->
            scope.launch {
                val at = position.value
                // Past either end it gets harder to pull
                val give = if ((at <= 0f && d > 0) || (at >= last && d < 0)) 0.3f else 1f
                position.snapTo((at - d / step * give).coerceIn(-0.4f, last + 0.4f))
            }
        }
        Box(
            Modifier.fillMaxSize().draggable(drag, Orientation.Horizontal, onDragStarted = { position.stop() }, onDragStopped = { v ->
                val speed = -v / step
                val target = (position.value + speed * 0.28f).roundToInt()
                if (target < 0 || target > last) feel.bump()
                glide(target, speed)
            })
        ) {
            for (i in (centre - 7).coerceAtLeast(0)..(centre + 7).coerceAtMost(covers.lastIndex)) key(covers[i].key) {
                Column(
                    Modifier.align(Alignment.TopCenter).offset(y = top).zIndex(100f - abs(i - centre)).graphicsLayer {
                        val d = i - position.value
                        val t = d.coerceIn(-1f, 1f)
                        translationX = t * px * 0.78f + (d - t) * px * 0.29f
                        rotationY = -t * 58f
                        cameraDistance = 14f
                        val z = 1f - 0.16f * abs(t)
                        scaleX = z
                        scaleY = z
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.36f)
                        alpha = (7.4f - abs(d)).coerceIn(0f, 1f)
                    }.clickable(remember { MutableInteractionSource() }, null, onClickLabel = if (i == centre) "Open" else "Show") {
                        if (i == centre) onOpen(i) else glide(i)
                    }.semantics { contentDescription = "${covers[i].title}, ${covers[i].subtitle}" }
                ) {
                    CoverArt(covers[i].artworkUrl, covers[i].title, Modifier.size(s))
                    Box(Modifier.size(s, s * 0.42f).clipToBounds().drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(listOf(Color(0x8C0A0C12), Color(0xFF0C0E14))))
                    }) { CoverArt(covers[i].artworkUrl, covers[i].title, Modifier.wrapContentHeight(Alignment.Top, unbounded = true).size(s).graphicsLayer { scaleY = -1f }) }
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000), Color.Black))).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val c = covers[centre]
            Text(c.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(c.subtitle, color = Color(0xFFB9C0CA), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (covers.size > 1) FlowSlider({ (position.value / last).coerceIn(0f, 1f) }, covers.size, Modifier.widthIn(max = 420.dp).fillMaxWidth(), { r -> scope.launch { position.snapTo(r * last) } }) { glide(position.value.roundToInt()) }
        }
    }
}

@Composable
private fun FlowSlider(at: () -> Float, count: Int, modifier: Modifier, onMove: (Float) -> Unit, onEnd: () -> Unit) {
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    Canvas(modifier.height(30.dp).semantics { contentDescription = "Cover flow position" }.slide(24.dp, {}, { move(it) }, { end() })) {
        val h = 12.dp.toPx()
        val y = (size.height - h) / 2
        val r = CornerRadius(h / 2)
        drawRoundRect(Color(0xFF1B1E25), Offset(0f, y), Size(size.width, h), r)
        drawRoundRect(Color(0xFF4A505A), Offset(0f, y), Size(size.width, h), r, style = Stroke(1.dp.toPx()))
        val w = (size.width / count).coerceIn(48.dp.toPx(), size.width * 0.5f)
        val x = (size.width - w) * at()
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF9AA1AC), Color(0xFF5B626D)), y, y + h), Offset(x, y), Size(w, h), r)
    }
}
