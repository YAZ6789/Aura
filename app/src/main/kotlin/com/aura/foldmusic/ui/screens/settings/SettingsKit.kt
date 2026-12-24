package com.aura.foldmusic.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraGlyph
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** The settings palette: warm near-black, soft white, and one accent taken from the current colors. */
internal object Paper {
    val Base = Color(0xFF1B1A18)
    val Raised = Color(0xFF282623)
    val Button = Color(0xFF3A3732)
    val Line = Color(0xFF312F2B)
    val Track = Color(0xFF45413B)
    val Ink = Color(0xFFF4F0E8)
    val Soft = Color(0xFFABA498)
}

/** Everything the controls below need to know, handed down once. */
internal class Kit(
    val controller: AuraController,
    val accent: Color,
    val onAccent: Color,
    val hapticsOn: Boolean,
    /** A setting to scroll to and briefly light up, after picking it in search. */
    val found: String?
) {
    fun tap() = controller.haptics.tap(hapticsOn)
    fun toggle(on: Boolean) = controller.haptics.toggle(on, hapticsOn)
    fun mark() = controller.haptics.faderDetent(hapticsOn)
    fun end() = controller.haptics.menuBoundaryBump(hapticsOn)
    fun success() = controller.haptics.success(hapticsOn)
    fun refuse() = controller.haptics.refuse(hapticsOn)
}

internal val LocalKit = compositionLocalOf<Kit> { error("Settings controls need a Kit") }

@Composable
internal fun rememberKit(state: AuraUiState, controller: AuraController, found: String? = null): Kit {
    val glow = state.activeGlowColors.firstOrNull() ?: RGBColor.defaultPalette.first()
    return remember(glow, state.glowSettings.hapticControls, found) {
        val accent = ColorLab.onDark(glow)
        Kit(controller, accent.composeColor, ColorLab.inkOn(accent).composeColor, state.glowSettings.hapticControls, found)
    }
}

internal val Edge = 24.dp

// ---------------------------------------------------------------------------------------------------------------------
// Words
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, color = Paper.Ink, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, modifier = modifier)

@Composable
internal fun Label(text: String, modifier: Modifier = Modifier, color: Color = Paper.Ink, maxLines: Int = 2, weight: FontWeight = FontWeight.Normal) =
    Text(text, color = color, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = weight, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier)

@Composable
internal fun Note(text: String, modifier: Modifier = Modifier, color: Color = Paper.Soft, maxLines: Int = 6, align: TextAlign = TextAlign.Start) =
    Text(text, color = color, fontSize = 14.sp, lineHeight = 19.sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align, modifier = modifier)

// ---------------------------------------------------------------------------------------------------------------------
// Layout
// ---------------------------------------------------------------------------------------------------------------------

/** A run of related settings: a quiet heading and rows, no box around them. */
@Composable
internal fun Group(title: String? = null, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = if (title != null) 30.dp else 18.dp)) {
        if (title != null) Text(
            title, color = Paper.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Edge).padding(bottom = if (note != null) 3.dp else 10.dp)
        )
        if (note != null) Note(note, Modifier.padding(horizontal = Edge).padding(bottom = 12.dp))
        content()
    }
}

@Composable
internal fun Line(inset: Dp = Edge) {
    Box(Modifier.fillMaxWidth().padding(start = inset, end = Edge).height(1.dp).background(Paper.Line))
}

/** The scrolling part of a page, so a row can ask to be brought up. */
internal class PageScroll(val state: ScrollState) {
    var content: LayoutCoordinates? = null
}

internal val LocalPageScroll = compositionLocalOf<PageScroll?> { null }

/** Lets search find a row: scrolls it into view and lights it up for a moment. */
internal fun Modifier.findable(key: String): Modifier = composed {
    val kit = LocalKit.current
    val page = LocalPageScroll.current
    val found = kit.found == key
    val headroom = with(LocalDensity.current) { 110.dp.toPx() }
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var lit by remember { mutableStateOf(false) }
    val glow by animateColorAsState(kit.accent.copy(alpha = if (lit) 0.16f else 0f), tween(if (lit) 200 else 900), label = "found")
    LaunchedEffect(found) {
        if (!found) return@LaunchedEffect
        delay(380) // after the page has slid in
        val content = page?.content?.takeIf { it.isAttached }
        val row = place[0]?.takeIf { it.isAttached }
        if (content != null && row != null) {
            page.state.animateScrollTo((content.localPositionOf(row, Offset.Zero).y - headroom).roundToInt().coerceAtLeast(0), spring(0.95f, 260f))
        }
        lit = true
        delay(1100)
        lit = false
    }
    onGloballyPositioned { place[0] = it }.background(glow)
}

/** Rarely used settings, tucked away. Opens by itself when search lands on something inside it. */
@Composable
internal fun More(keys: Set<String> = emptySet(), title: String = "More", content: @Composable ColumnScope.() -> Unit) {
    val kit = LocalKit.current
    var open by remember { mutableStateOf(kit.found in keys) }
    LaunchedEffect(kit.found) { if (kit.found in keys) open = true }
    val turn by animateFloatAsState(if (open) 90f else 0f, spring(0.75f, 420f), label = "more")
    Column(Modifier.fillMaxWidth().padding(top = 26.dp)) {
        Line()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { kit.tap(); open = !open }.heightIn(min = 60.dp).padding(horizontal = Edge)
        ) {
            Label(title, Modifier.weight(1f))
            AuraIcon(AuraIcons.Chevron, null, Modifier.graphicsLayer { rotationZ = turn }, Paper.Soft, size = 18.dp)
        }
        AnimatedVisibility(
            open,
            enter = expandVertically(spring(0.9f, 380f)) + fadeIn(tween(220)),
            exit = shrinkVertically(spring(1f, 500f)) + fadeOut(tween(120))
        ) { Column(content = content) }
        if (!open) Line()
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Rows
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun SwitchRow(key: String, title: String, note: String? = null, on: Boolean, onChange: (Boolean) -> Unit) {
    val kit = LocalKit.current
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .findable(key)
            .fillMaxWidth()
            .toggleable(on, touch, null, role = Role.Switch) { kit.toggle(it); onChange(it) }
            .heightIn(min = 60.dp)
            .padding(horizontal = Edge, vertical = 10.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(title)
            if (note != null) Note(note)
        }
        SwitchDrawing(on, pressed)
    }
}

/** The knob springs across and stretches under your finger. */
@Composable
private fun SwitchDrawing(on: Boolean, pressed: Boolean) {
    val accent = LocalKit.current.accent
    val at by animateFloatAsState(if (on) 1f else 0f, spring(0.68f, 480f), label = "switch")
    val squash by animateFloatAsState(if (pressed) 1f else 0f, spring(0.7f, 700f), label = "switch_press")
    Canvas(Modifier.size(52.dp, 32.dp)) {
        drawRoundRect(lerp(Paper.Track, accent, at.coerceIn(0f, 1f)), cornerRadius = CornerRadius(size.height / 2))
        val h = 24.dp.toPx() - squash * 1.5.dp.toPx()
        val w = 24.dp.toPx() + squash * 6.dp.toPx()
        val pad = 4.dp.toPx()
        val x = pad + (size.width - pad * 2 - w) * at
        val y = (size.height - h) / 2
        drawRoundRect(Color.Black.copy(alpha = 0.18f), Offset(x, y + 1.dp.toPx()), Size(w, h), CornerRadius(h / 2))
        drawRoundRect(lerp(Color(0xFFD5CFC4), Color.White, at.coerceIn(0f, 1f)), Offset(x, y), Size(w, h), CornerRadius(h / 2))
    }
}

@Composable
internal fun ActionRow(
    title: String,
    note: String? = null,
    glyph: AuraGlyph? = null,
    key: String? = null,
    ending: AuraGlyph? = AuraIcons.Chevron,
    onClick: () -> Unit
) {
    val kit = LocalKit.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .then(if (key != null) Modifier.findable(key) else Modifier)
            .fillMaxWidth()
            .clickable { kit.tap(); onClick() }
            .heightIn(min = 60.dp)
            .padding(horizontal = Edge, vertical = 10.dp)
    ) {
        if (glyph != null) AuraIcon(glyph, null, tint = Paper.Ink, accent = kit.accent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(title)
            if (note != null) Note(note)
        }
        if (ending != null) AuraIcon(ending, null, tint = Paper.Soft, size = 18.dp)
    }
}

@Composable
internal fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    glyph: AuraGlyph? = null,
    strong: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val kit = LocalKit.current
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.965f else 1f, spring(0.55f, 700f), label = "pill")
    val ink = if (strong) kit.onAccent else Paper.Ink
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .scale(s)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(CircleShape)
            .background(if (strong) kit.accent else Paper.Button)
            .clickable(touch, null, enabled) { kit.tap(); onClick() }
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp)
    ) {
        if (glyph != null) AuraIcon(glyph, null, tint = ink, size = 20.dp)
        Text(text, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun RoundButton(glyph: AuraGlyph, label: String, modifier: Modifier = Modifier, filled: Boolean = true, onClick: () -> Unit) {
    val kit = LocalKit.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(48.dp).clip(CircleShape).background(if (filled) Paper.Raised else Color.Transparent)
            .clickable { kit.tap(); onClick() }
            .semantics { contentDescription = label }
    ) { AuraIcon(glyph, null, tint = Paper.Ink, size = 22.dp) }
}

/** Two to four choices side by side, with a marker that slides between them. */
@Composable
internal fun <T> Segments(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onPick: (T) -> Unit) {
    val kit = LocalKit.current
    val index = options.indexOfFirst { it.first == selected }
    val at by animateFloatAsState(index.coerceAtLeast(0).toFloat(), spring(0.78f, 420f), label = "segment")
    BoxWithConstraints(
        modifier.padding(horizontal = Edge).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp)).background(Paper.Raised).padding(4.dp)
    ) {
        val w = maxWidth / options.size
        if (index >= 0) Box(Modifier.offset(x = w * at).width(w).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Paper.Ink))
        Row {
            options.forEachIndexed { i, (value, text) ->
                val ink by animateColorAsState(if (i == index) Paper.Base else Paper.Ink, tween(160), label = "segment_ink")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.width(w).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                        .selectable(i == index, remember { MutableInteractionSource() }, null, role = Role.RadioButton) { kit.mark(); onPick(value) }
                ) { Text(text, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
            }
        }
    }
}

/** Many short choices in wrapping rows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> Chips(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onPick: (T) -> Unit) {
    val kit = LocalKit.current
    FlowRow(
        modifier.padding(horizontal = Edge),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, text) ->
            val sel = value == selected
            val fill by animateColorAsState(if (sel) Paper.Ink else Paper.Raised, tween(160), label = "chip")
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(fill)
                    .selectable(sel, role = Role.RadioButton) { kit.mark(); onPick(value) }
                    .padding(horizontal = 16.dp)
            ) { Text(text, color = if (sel) Paper.Base else Paper.Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
        }
    }
}

/** Where a slider likes to stop, from 0 to 1, in order. */
private class Stops(range: ClosedFloatingPointRange<Float>, suggested: List<Float>, val steps: Int) {
    /** The two ends and the suggested spots. */
    val main = (listOf(0f, 1f) + suggested.map { ((it - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f) }).distinct().sorted()
    val all = if (steps > 0) List(steps + 1) { it / steps.toFloat() } else main

    /** The stop that holds on to [p], or -1. With [steps] there is always one; otherwise only one within [reach]. */
    fun near(p: Float, reach: Float): Int {
        val i = all.indices.minBy { abs(all[it] - p) }
        return if (steps > 0 || abs(all[i] - p) <= reach) i else -1
    }

    fun isMain(i: Int) = i >= 0 && main.any { abs(it - all[i]) < 0.001f }
}

/**
 * A slider that catches at its ends and at the [suggested] spots, or at every one of its [steps]. A line under the track
 * marks each of them, and a tick can be felt as it catches.
 */
@Composable
internal fun SliderRow(
    key: String,
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    suggested: List<Float> = emptyList(),
    shown: String = "${(((value - range.start) / (range.endInclusive - range.start)) * 100).roundToInt()}%",
    steps: Int = 0,
    track: Brush? = null,
    fromCenter: Boolean = false,
    onChange: (Float) -> Unit
) {
    val kit = LocalKit.current
    val span = range.endInclusive - range.start
    val change by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(((value - range.start) / span).coerceIn(0f, 1f))
    val stops = remember(range, suggested, steps) { Stops(range, suggested, steps) }
    var dragging by remember { mutableStateOf(false) }
    var raw by remember { mutableFloatStateOf(current) }
    var held by remember { mutableIntStateOf(stops.near(current, 0.001f)) }
    val pad = with(LocalDensity.current) { 12.dp.toPx() }
    val reach = with(LocalDensity.current) { 9.dp.toPx() }
    var width by remember { mutableFloatStateOf(1f) }
    val at by animateFloatAsState(current, if (dragging && steps == 0) spring(1f, 4000f) else spring(0.8f, 600f), label = "slider")
    val grow by animateFloatAsState(if (dragging) 1f else 0f, spring(0.6f, 600f), label = "slider_grow")

    fun move(to: Float) {
        raw = to
        val p = raw.coerceIn(0f, 1f)
        val stop = stops.near(p, reach / width)
        if (stop != held) { held = stop; if (stops.isMain(stop)) kit.end() else if (stop >= 0) kit.mark() }
        change(range.start + (if (stop >= 0) stops.all[stop] else p) * span)
    }

    Column(Modifier.findable(key).fillMaxWidth().padding(horizontal = Edge, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(title, Modifier.weight(1f))
            Note(shown)
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .onSizeChanged { width = it.width - pad * 2 }
                .semantics {
                    contentDescription = title
                    stateDescription = shown
                    progressBarRangeInfo = ProgressBarRangeInfo(value, range)
                    setProgress { change(it.coerceIn(range.start, range.endInclusive)); true }
                }
                .pointerInput(stops) {
                    detectTapGestures { held = -1; move((it.x - pad) / width) }
                }
                .draggable(
                    rememberDraggableState { dx -> move(raw + dx / width) },
                    Orientation.Horizontal,
                    onDragStarted = { raw = current; held = stops.near(current, 0.001f); dragging = true },
                    onDragStopped = { dragging = false }
                )
        ) {
            val y = 21.dp.toPx()
            val h = (if (track != null) 12 else 6).dp.toPx() + grow * 3.dp.toPx()
            val x = pad + width * at
            for (i in stops.all.indices) {
                val main = stops.isMain(i)
                val markX = pad + width * stops.all[i]
                val on = abs(stops.all[i] - at) < 0.004f
                val top = 38.dp.toPx()
                drawLine(
                    if (on) kit.accent else if (main) Paper.Soft else Paper.Track,
                    Offset(markX, top), Offset(markX, top + (if (main) 6 else 3).dp.toPx()), (if (main) 2f else 1.2f).dp.toPx(), StrokeCap.Round
                )
            }
            if (track != null) {
                drawRoundRect(track, Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
            } else {
                drawRoundRect(Paper.Track, Offset(pad - h / 2, y - h / 2), Size(width + h, h), CornerRadius(h / 2))
                val from = if (fromCenter) pad + width / 2 else pad
                val a = minOf(from, x)
                val b = maxOf(from, x)
                drawRoundRect(kit.accent, Offset(a - h / 2, y - h / 2), Size(b - a + h, h), CornerRadius(h / 2))
            }
            val r = 11.dp.toPx() + grow * 2.dp.toPx()
            drawCircle(Color.Black.copy(alpha = 0.28f), r + 1.dp.toPx(), Offset(x, y + 1.dp.toPx()))
            drawCircle(Color.White, r, Offset(x, y))
        }
    }
}

/** What the two ends of a slider stand for, right under it. */
@Composable
internal fun Ends(low: String, high: String) = Row(Modifier.padding(horizontal = Edge)) {
    Note(low, Modifier.weight(1f))
    Note(high)
}

/** Tappable tiles with color dots, two across. */
@Composable
internal fun <T> SwatchGrid(items: List<T>, selected: T?, label: (T) -> String, swatches: (T) -> List<Color>, onPick: (T) -> Unit) {
    val kit = LocalKit.current
    Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f).pickable(item == selected) { kit.mark(); onPick(item) }.height(56.dp).padding(horizontal = 14.dp)
                    ) {
                        Dots(swatches(item))
                        Text(label(item), color = Paper.Ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Shared look for anything you choose from a set: raised, with an accent ring when chosen. */
internal fun Modifier.pickable(selected: Boolean, radius: Dp = 16.dp, onClick: () -> Unit): Modifier = composed {
    val ring by animateColorAsState(LocalKit.current.accent.copy(alpha = if (selected) 1f else 0f), tween(180), label = "ring")
    clip(RoundedCornerShape(radius)).background(Paper.Raised).border(2.dp, ring, RoundedCornerShape(radius))
        .selectable(selected, role = Role.RadioButton, onClick = onClick)
}

@Composable
internal fun Dots(colors: List<Color>, size: Dp = 22.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(-(size * 0.34f))) {
        colors.forEach { Box(Modifier.size(size).clip(CircleShape).background(it).border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)) }
    }
}

@Composable
internal fun ButtonsRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.padding(horizontal = Edge, vertical = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}
