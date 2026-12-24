package com.aura.foldmusic.ui.screens

import com.aura.foldmusic.ui.components.Symbols
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.GlassCircleButton
import com.aura.foldmusic.ui.components.SongCover
import com.aura.foldmusic.ui.components.SongRow
import com.aura.foldmusic.ui.components.queueing

/** Lets a list run out softly instead of being cut off above the buttons. */
internal fun Modifier.softEnd(from: Float = 0.90f): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()
    drawRect(Brush.verticalGradient(from to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}

/** The same song can be in a playlist or a queue twice, and a list can't have the same key twice. */
internal fun <T> uniqueKeys(songs: List<T>, name: (T) -> String): List<String> { val seen = HashMap<String, Int>(); return songs.map { name(it).let { n -> "$n#${seen.merge(n, 1, Int::plus)}" } } }

/** What plays next, told by its covers: the next song large, the ones after it in line. */
@Composable
fun QueueView(state: AuraUiState, controller: AuraController, onImportLocalAudio: () -> Unit, modifier: Modifier = Modifier) {
    val songs = state.upcomingTracks
    val mine = state.activeSource == MusicSourceKind.LOCAL_FILES
    val keys = remember(songs) { uniqueKeys(songs) { it.id } }
    fun play(t: Track) { controller.haptics.mechanicalClick(state.glowSettings.hapticControls); controller.selectTrack(t.id) }

    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(state.upcomingTitle, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (state.canShuffle) GlassCircleButton(Symbols.Shuffle, "Shuffle", 44.dp, 19.dp, isActive = state.isShuffleEnabled, onClick = { controller.toggleShuffle() })
            if (state.canShuffle) GlassCircleButton(Symbols.Repeat, "Repeat", 44.dp, 19.dp, isActive = state.isRepeatEnabled, onClick = { controller.toggleRepeat() })
            // Adding files only makes sense when your own files are playing, or when there is nothing else here
            if (mine || songs.isEmpty()) GlassCircleButton(Symbols.Add, "Add music files", 44.dp, 20.dp, onClick = onImportLocalAudio)
        }

        if (songs.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                Text("Songs show up here as you play them. Tap + to add music files from this phone.", color = Color.White.copy(alpha = 0.70f), fontSize = 16.sp)
            }
            return@Column
        }

        LazyColumn(Modifier.weight(1f).fillMaxWidth().softEnd(), contentPadding = PaddingValues(bottom = 40.dp)) {
            itemsIndexed(songs, key = { i, _ -> keys[i] }) { i, track ->
                if (i == 0 && state.upcomingTitle == "Up Next") Row(
                    Modifier.animateItem().fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp)).clickable { play(track) }.padding(6.dp),
                    Arrangement.spacedBy(18.dp), Alignment.CenterVertically
                ) {
                    SongCover(controller, track, 116.dp, corner = 14.dp)
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, Modifier.padding(top = 3.dp), color = Color.White.copy(alpha = 0.72f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else SongRow(
                    track.title, track.artist, { play(track) }, Modifier.animateItem(), onHold = if (mine || state.hasLiveQueue) null else controller.queueing(track), cover = { SongCover(controller, track, 54.dp) },
                    end = {
                        if (i > 0 && mine) GlassCircleButton(Symbols.ArrowUpward, "Play this sooner", 44.dp, 18.dp, onClick = { controller.moveUpcomingTrackUp(track.id) })
                    }
                )
            }
        }
    }
}
