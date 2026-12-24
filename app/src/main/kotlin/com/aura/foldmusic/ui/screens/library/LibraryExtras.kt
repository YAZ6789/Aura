package com.aura.foldmusic.ui.screens.library

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.foldmusic.R
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.rendering.SoftLayer
import com.aura.foldmusic.rendering.VisualizerShader
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LiveBeat
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.paced
import com.aura.foldmusic.ui.screens.decks.ClassicIpodDeck
import kotlin.math.exp
import kotlinx.coroutines.delay

// Two things to bring up over the window: the light show, and an iPod in its dock

/** The light show over the whole screen, until it is tapped. The name of the song shows when it starts, and at every new song. */
@Composable
internal fun Visualizer(on: Boolean, state: AuraUiState, onClose: () -> Unit) {
    AnimatedVisibility(on, enter = fadeIn(tween(650)), exit = fadeOut(tween(420))) {
        BackHandler(LocalSeen.current, onClose)
        Box(
            Modifier.fillMaxSize().background(Color.Black).clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Back to iTunes", role = Role.Button, onClick = onClose)
                .semantics { contentDescription = "Visualizer" }
        ) {
            Show(state.isPlaying, remember(state.activeGlowColors) { state.activeGlowColors.mapIndexed(::strong) })
            val track = state.currentTrack
            var told by remember { mutableStateOf(true) }
            LaunchedEffect(track?.title, track?.artist) { told = true; delay(6_000); told = false }
            AnimatedVisibility(told, Modifier.align(Alignment.BottomStart).padding(start = 32.dp, bottom = 34.dp), enter = fadeIn(tween(500)), exit = fadeOut(tween(1200))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val art = remember(state.currentArtwork) { state.currentArtwork?.takeIf { !it.isRecycled }?.asImageBitmap() }
                    if (art != null) Image(art, null, Modifier.padding(end = 16.dp).size(78.dp).border(1.dp, Color.White.copy(alpha = 0.45f)), contentScale = ContentScale.Crop)
                    Column {
                        val shade = TextStyle(shadow = Shadow(Color.Black, blurRadius = 14f))
                        Text(track?.title ?: "Nothing playing", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = shade)
                        if (track != null) Text(track.artist, color = Color.White.copy(alpha = 0.86f), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = shade)
                        Text("Tap to go back", Modifier.padding(top = 4.dp), Color.White.copy(alpha = 0.70f), fontSize = 14.sp, style = shade)
                    }
                }
            }
        }
    }
}

/** A color of the song as a light: covers are often dull, the show never is. One without any color gets a blue or violet. */
private fun strong(i: Int, color: RGBColor) = ColorLab.toLch(color).let {
    ColorLab.fromLch(it.l.coerceIn(0.58, 0.80), it.c.coerceIn(0.15, 0.27), if (it.c < 0.025) 235.0 + i * 26 else it.h)
}

/** What the show has heard so far, eased on the clock of the screen. */
private class Heard(colors: List<RGBColor>) {
    val shader = RuntimeShader(VisualizerShader.source)
    val paint = Paint().apply { shader = this@Heard.shader }
    val layer = SoftLayer()
    val all = listOf(Rect())
    val colors = Array(4) { colors.getOrElse(it) { RGBColor.defaultPalette[it] }.floatArray }
    var time = 0f
    var kick = 0f
    var bass = 0f
    var mid = 0f
    var treble = 0f
    var voice = 0f

    /** False once the music has stopped and everything has sunk to rest. */
    fun step(dt: Float, plays: Boolean, to: List<RGBColor>): Boolean {
        val sound = LiveBeat.sound
        fun ease(v: Float, to: Float, up: Float, down: Float) = v + (to - v) * (1f - exp(-dt / if (to > v) up else down))
        val now = SystemClock.elapsedRealtime()
        kick = ease(kick, if (plays && now - sound.lastBeat(now) < 70L) sound.beat.strength else 0f, 0.012f, 0.20f)
        bass = ease(bass, if (plays) sound.bass else 0f, 0.05f, 0.30f)
        mid = ease(mid, if (plays) sound.mid else 0f, 0.06f, 0.25f)
        treble = ease(treble, if (plays) sound.treble else 0f, 0.04f, 0.18f)
        voice = ease(voice, if (plays) sound.voice else 0f, 0.08f, 0.35f)
        time += dt * (0.35f + 0.75f * bass + 0.5f * kick)
        for (i in 0 until 4) { val c = to.getOrNull(i) ?: continue; for (k in 0 until 3) colors[i][k] = ease(colors[i][k], (if (k == 0) c.r else if (k == 1) c.g else c.b).toFloat(), 0.6f, 0.6f) }
        return plays || bass > 0.01f || kick > 0.01f || voice > 0.01f
    }
}

@Composable
private fun Show(plays: Boolean, colors: List<RGBColor>) {
    val heard = remember { Heard(colors) }
    val frame = remember { mutableIntStateOf(0) }
    val seen = LocalSeen.current
    val latest by rememberUpdatedState(colors)
    LaunchedEffect(plays, seen) { if (seen) paced { dt -> heard.step(dt, plays, latest).also { frame.intValue++ } } }
    DisposableEffect(Unit) { onDispose { heard.layer.forget() } }
    Canvas(Modifier.fillMaxSize()) {
        frame.intValue
        with(heard) {
            shader.setFloatUniform("uResolution", size.width, size.height)
            shader.setFloatUniform("uTime", time)
            shader.setFloatUniform("uKick", kick)
            shader.setFloatUniform("uBass", bass)
            shader.setFloatUniform("uMid", mid)
            shader.setFloatUniform("uTreble", treble)
            shader.setFloatUniform("uVoice", voice)
            for (i in 0 until 4) this.colors[i].let { shader.setFloatUniform(NAMES[i], it[0], it[1], it[2], 1f) }
            all[0].set(0, 0, size.width.toInt(), size.height.toInt())
            val canvas = drawContext.canvas.nativeCanvas
            if (canvas.isHardwareAccelerated) { layer.record(all[0].width(), all[0].height(), VisualizerShader.SHRINK, all, paint); layer.draw(canvas, VisualizerShader.SHRINK, all) }
            else canvas.drawRect(all[0], paint)
        }
    }
}

private val NAMES = Array(4) { "uColor$it" }

/** Your iPod, rising in its dock at the lower right. It works as it does on the outer screen. */
@Composable
internal fun DockedIpod(up: Boolean, controller: AuraController, onAway: () -> Unit) {
    AnimatedVisibility(
        up, Modifier.fillMaxSize(),
        enter = slideInVertically(spring(0.80f, 260f)) { it } + fadeIn(tween(120)), exit = slideOutVertically(tween(320)) { it } + fadeOut(tween(300))
    ) {
        BackHandler(LocalSeen.current, onAway)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)).padding(bottom = 58.dp, end = 30.dp), Alignment.BottomEnd) {
            val h = minOf(maxHeight - 40.dp, 600.dp)
            val w = h * 0.625f
            val state by controller.uiState.collectAsStateWithLifecycle()
            val dark = LocalLook.current.dark
            // The pointer stops here, or the song behind it would start
            Box(Modifier.size(w * 1.16f, h).pointerInput(Unit) {}, Alignment.BottomCenter) {
                val shape = RoundedCornerShape(w * 0.085f)
                Box(Modifier.padding(bottom = 16.dp).size(w * 0.97f, h - 16.dp).shadow(22.dp, shape).clip(shape)) { ClassicIpodDeck(state, controller) }
                Canvas(Modifier.size(w * 1.16f, 34.dp)) { dock(dark) }
            }
        }
    }
}

/** The front of the dock: a smooth block with a lip the iPod stands behind. */
private fun DrawScope.dock(dark: Boolean) {
    val colors = if (dark) listOf(Color(0xFF6A6E74), Color(0xFF3D4044), Color(0xFF26282B)) else listOf(Color.White, Color(0xFFF1F2F4), Color(0xFFC9CDD2))
    val block = Path().apply {
        moveTo(size.width * 0.045f, 0f)
        lineTo(size.width * 0.955f, 0f)
        quadraticTo(size.width * 0.985f, size.height * 0.10f, size.width, size.height)
        lineTo(0f, size.height)
        quadraticTo(size.width * 0.015f, size.height * 0.10f, size.width * 0.045f, 0f)
        close()
    }
    drawPath(block, Brush.verticalGradient(colors))
    drawLine(Color.White.copy(alpha = if (dark) 0.35f else 1f), Offset(size.width * 0.05f, 1.dp.toPx()), Offset(size.width * 0.95f, 1.dp.toPx()), 1.5.dp.toPx())
    drawPath(block, Color.Black.copy(alpha = 0.28f), style = Stroke(1.dp.toPx()))
}
