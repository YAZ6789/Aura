package com.aura.foldmusic.ui.screens.settings

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.ColorMix
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.deleteMix
import com.aura.foldmusic.services.saveMix
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random

private const val MAX_CHROMA = 0.26

/** Hue, colorfulness and lightness kept apart, so a grey still remembers which color it came from. */
private data class Tone(val h: Double, val c: Double, val l: Double) {
    val color: RGBColor get() = ColorLab.fromLch(l, c, h)
}

private fun RGBColor.tone() = ColorLab.toLch(this).let { Tone((it.h + 360) % 360, it.c.coerceIn(0.0, MAX_CHROMA), it.l) }

@Composable
internal fun MixEditor(state: AuraUiState, controller: AuraController, editing: ColorMix?, onDone: () -> Unit) {
    val kit = LocalKit.current
    val focus = LocalFocusManager.current
    val tones = remember(editing?.id) { mutableStateListOf<Tone>().apply { addAll(((editing?.colors ?: state.activeGlowColors) + RGBColor.defaultPalette).take(4).map { it.tone() }) } }
    var chosen by remember { mutableIntStateOf(0) }
    var name by remember(editing?.id) { mutableStateOf(editing?.name ?: "") }
    var confirming by remember { mutableStateOf(false) }
    val colors = tones.map { it.color }
    val tone = tones[chosen]

    Box(Modifier.padding(horizontal = Edge).padding(top = 8.dp).fillMaxWidth().height(130.dp).clip(RoundedCornerShape(24.dp))) {
        ColorField(colors, state.isPlaying, Modifier.fillMaxSize())
        PillButton("Surprise me", Modifier.align(Alignment.BottomStart).padding(14.dp), AuraIcons.Surprise, strong = false) {
            ColorLab.harmony(Random.nextFloat() * 360f).forEachIndexed { i, c -> tones[i] = c.tone() }
        }
        Box(Modifier.align(Alignment.CenterEnd).padding(16.dp)) { GlowPreview(state, colors, Modifier.height(98.dp).fillMaxWidth(0.36f), alwaysOn = true) }
    }

    Row(Modifier.padding(horizontal = Edge).padding(top = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEachIndexed { i, c ->
            val sel = i == chosen
            val inset by animateDpAsState(if (sel) 5.dp else 0.dp, spring(0.6f, 500f), label = "well")
            val gap = inset.coerceAtLeast(0.dp) // the spring swings past its end, and padding below zero closes the app
            val ring by animateColorAsState(Paper.Ink.copy(alpha = if (sel) 1f else 0f), label = "well_ring")
            Box(
                Modifier.weight(1f).height(60.dp).border(2.5.dp, ring, RoundedCornerShape(18.dp)).padding(gap)
                    .clip(RoundedCornerShape(18.dp - gap * 0.8f)).background(c.composeColor)
                    .selectable(sel, role = Role.RadioButton) { kit.mark(); chosen = i }
                    .semantics { contentDescription = "Color ${i + 1}" }
            )
        }
    }

    HuePad(tone, Modifier.padding(horizontal = Edge).padding(top = 16.dp).fillMaxWidth().height(190.dp)) { h, c -> tones[chosen] = tones[chosen].copy(h = h, c = c) }

    val ramp = remember(tone.h, tone.c) { Brush.horizontalGradient(List(9) { ColorLab.fromLch(0.25 + it * 0.0875, tone.c, tone.h).composeColor }) }
    Box(Modifier.padding(top = 8.dp)) {
        SliderRow("lightness", "Lightness", tone.l.toFloat(), 0.25f..0.95f, Usual.lightness, track = ramp) { v -> tones[chosen] = tones[chosen].copy(l = v.toDouble()) }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = Edge, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper.Raised).heightIn(min = 56.dp).padding(horizontal = 18.dp)
    ) {
        BasicTextField(
            name, { name = it.take(24) },
            singleLine = true,
            textStyle = TextStyle(color = Paper.Ink, fontSize = 17.sp),
            cursorBrush = SolidColor(kit.accent),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Name of this mix" },
            decorationBox = { field -> if (name.isEmpty()) Label("Name it", color = Paper.Soft); field() }
        )
    }

    ButtonsRow {
        PillButton("Save", Modifier.weight(1f)) {
            controller.saveMix(ColorMix(editing?.id ?: UUID.randomUUID().toString(), name.trim().ifEmpty { nextName(state.glowSettings.savedMixes) }, colors))
            kit.success()
            onDone()
        }
    }
    if (editing != null) {
        if (!confirming) ButtonsRow { PillButton("Delete this mix", Modifier.weight(1f), AuraIcons.Trash, strong = false) { confirming = true } }
        else Confirm("Delete “${editing.name}”? This can't be undone.", "Delete", { confirming = false }) { controller.deleteMix(editing.id); onDone() }
    }
}

private fun nextName(mixes: List<ColorMix>): String = generateSequence(1) { it + 1 }.map { "Mix $it" }.first { n -> mixes.none { it.name == n } }

/** Left to right goes around the rainbow; up is more colorful, down fades to grey. */
@Composable
private fun HuePad(tone: Tone, modifier: Modifier, onChange: (h: Double, c: Double) -> Unit) {
    val kit = LocalKit.current
    val change by rememberUpdatedState(onChange)
    var held by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (held) 1f else 0f, spring(0.55f, 500f), label = "pad")
    // Repainted only in steps of lightness, small, and off the main thread
    val step = (tone.l * 24).roundToInt()
    val field by produceState<ImageBitmap?>(null, step) {
        value = withContext(Dispatchers.Default) {
            val w = 72
            val h = 20
            val px = IntArray(w * h) { i -> ColorLab.fromLch(step / 24.0, MAX_CHROMA * (1 - (i / w) / (h - 1.0)), (i % w) * 360.0 / (w - 1)).composeColor.toArgb() }
            Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
    Canvas(
        modifier
            .semantics { contentDescription = "Pick a color" }
            .clip(RoundedCornerShape(22.dp))
            .background(Paper.Raised)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var sector = -1
                    fun pick(p: Offset) {
                        val x = (p.x / size.width).coerceIn(0f, 1f)
                        val y = (p.y / size.height).coerceIn(0f, 1f)
                        val now = (x * 12).toInt() * 10 + (y * 4).toInt()
                        if (now != sector) { sector = now; kit.mark() }
                        change(x * 360.0, (1 - y) * MAX_CHROMA)
                    }
                    held = true
                    down.consume()
                    pick(down.position)
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!e.pressed) break
                        e.consume()
                        pick(e.position)
                    }
                    held = false
                }
            }
    ) {
        field?.let { drawImage(it, IntOffset.Zero, IntSize(it.width, it.height), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High) }
        val r = 15.dp.toPx() + grow * 9.dp.toPx()
        val p = Offset(
            (tone.h / 360 * size.width).toFloat().coerceIn(r * 0.8f, size.width - r * 0.8f),
            ((1 - tone.c / MAX_CHROMA) * size.height).toFloat().coerceIn(r * 0.8f, size.height - r * 0.8f)
        )
        drawCircle(Color.Black.copy(alpha = 0.30f), r + 2.dp.toPx(), p + Offset(0f, 1.5.dp.toPx()))
        drawCircle(tone.color.composeColor, r, p)
        drawCircle(Color.White, r, p, style = Stroke(3.dp.toPx()))
    }
}
