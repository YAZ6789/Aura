package com.aura.foldmusic.ui.screens

import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.HeardMonth
import com.aura.foldmusic.services.InkLine
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.Mixtape
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.GlassCircleButton
import com.aura.foldmusic.ui.components.SongCover
import com.aura.foldmusic.ui.components.SongRow
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.MixtapeFace
import com.aura.foldmusic.ui.screens.decks.TapeGeometry
import com.aura.foldmusic.ui.screens.decks.TapePaper
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Ink = Color(0xFFF6F2EA)
private val InkSoft = Color(0xFFBDB7AC)
private val Desk = Brush.verticalGradient(listOf(Color(0xFF231D19), Color(0xFF14110F)))
private val Pens = listOf(
    "Blue" to Color(0xFF1F3F8F), "Black" to Color(0xFF1C1C1E), "Red" to Color(0xFFC22F26), "Green" to Color(0xFF1C7A4C), "Orange" to Color(0xFFDD6B1F), "Purple" to Color(0xFF6D3FA8)
)

internal fun LibraryTrack.asTrack() = Track(id = uri, title = title, artist = artist, album = album, duration = duration, remoteArtworkUrl = artworkUrl)

/** Your tapes on the shelf, side by side, after an empty one that is waiting to be filled. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TapeShelf(controller: AuraController, state: AuraUiState, modifier: Modifier = Modifier) {
    val tapes by controller.mixtapes.all.collectAsState()
    val haptics = state.glowSettings.hapticControls
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(if (tapes.isEmpty()) 0 else 1) { tapes.size + 1 }
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.drop(1).collect { controller.haptics.clickWheelTick(haptics) } }
    // A tape just made is the one to look at
    var known by remember { mutableIntStateOf(tapes.size) }
    LaunchedEffect(tapes.size) { if (tapes.size > known) pager.scrollToPage(1); known = tapes.size }
    val blank = remember { Mixtape(id = "blank", name = "", shell = CassetteDesign.BLUE.id) }

    BoxWithConstraints(modifier.fillMaxSize().background(Desk)) {
        val wide = min(maxWidth * 0.46f, maxHeight * 0.62f)
        val top = (maxHeight - wide * TapeGeometry.HEIGHT) * 0.40f
        HorizontalPager(
            pager, Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = (maxWidth - wide) / 2), pageSize = PageSize.Fixed(wide), pageSpacing = 30.dp,
            key = { i -> tapes.getOrNull(i - 1)?.id ?: "blank" }
        ) { i ->
            val tape = tapes.getOrNull(i - 1)
            val away = { abs(pager.currentPage + pager.currentPageOffsetFraction - i).coerceIn(0f, 1f) }
            Box(Modifier.fillMaxSize()) {
                MixtapeFace(
                    tape ?: blank, wide,
                    Modifier.offset(y = top).graphicsLayer { val s = 1f - 0.10f * away(); scaleX = s; scaleY = s; alpha = 1f - 0.45f * away() }
                        .semantics { contentDescription = tape?.name ?: "New mixtape" }
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                            if (i != pager.currentPage) scope.launch { pager.animateScrollToPage(i) }
                            else { controller.haptics.heavyDeckKey(haptics); controller.editTape(tape ?: controller.mixtapes.new()) }
                        }
                )
            }
        }
        val tape = tapes.getOrNull(pager.currentPage - 1)
        Column(
            Modifier.align(Alignment.TopCenter).offset(y = top + wide * TapeGeometry.HEIGHT + 34.dp).fillMaxWidth().padding(horizontal = 40.dp)
                .graphicsLayer { alpha = (1f - 1.7f * abs(pager.currentPageOffsetFraction)).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(tape?.name ?: "New mixtape", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (tape == null) "Pick the songs and write the label yourself" else if (tape.songs.isEmpty()) "Still empty" else songCount(tape),
                Modifier.padding(top = 3.dp), color = InkSoft, fontSize = 16.sp, textAlign = TextAlign.Center
            )
            Row(Modifier.padding(top = 18.dp), Arrangement.spacedBy(12.dp)) {
                if (tape == null) DeskPill("Make one", true) { controller.haptics.mechanicalClick(haptics); controller.editTape(controller.mixtapes.new()) }
                else {
                    if (tape.songs.isNotEmpty()) DeskPill("Play", true) { controller.haptics.heavyDeckKey(haptics); controller.playTape(tape); controller.closeShelf() }
                    DeskPill("Open", tape.songs.isEmpty()) { controller.haptics.mechanicalClick(haptics); controller.editTape(tape) }
                }
            }
        }
    }
}

private fun songCount(tape: Mixtape) = "${tape.songs.size} ${if (tape.songs.size == 1) "song" else "songs"}, ${HeardMonth.words(tape.seconds)}"

@Composable
private fun DeskPill(label: String, filled: Boolean, onClick: () -> Unit) = Text(
    label, Modifier.clip(CircleShape).background(if (filled) Ink else Color.White.copy(alpha = 0.14f)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 24.dp, vertical = 13.dp),
    color = if (filled) Color(0xFF14120F) else Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
)

/** Making a tape: write on its label with a finger on one side, fill it with songs on the other. Every change is kept at once. */
@Composable
fun TapeDesk(tape: Mixtape, state: AuraUiState, controller: AuraController) {
    val haptics = state.glowSettings.hapticControls
    val focus = LocalFocusManager.current
    var adding by remember(tape.id) { mutableStateOf(tape.songs.isEmpty()) }
    var asking by remember(tape.id) { mutableStateOf(false) }
    var pen by remember { mutableIntStateOf(0) }
    val close = {
        focus.clearFocus()
        controller.haptics.mechanicalClick(haptics)
        // An empty tape nobody wrote on or named isn't worth keeping
        if (tape.songs.isEmpty() && tape.ink.isEmpty() && tape.name.matches(Regex("Mixtape \\d+"))) controller.deleteTape(tape.id) else controller.editTape(null)
    }
    BackHandler(onBack = close)

    Box(Modifier.fillMaxSize().background(Desk).pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val across = maxWidth > maxHeight
            val left = @Composable { modifier: Modifier, wide: Dp ->
                Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Label(tape, wide, controller, haptics, pen) { pen = it }
                    AnimatedContent(asking, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "ask") { ask ->
                        if (ask) Column(Modifier.fillMaxWidth().padding(top = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Throw this tape away?", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(12.dp)) {
                                DeskPill("Keep it", false) { asking = false }
                                DeskPill("Throw away", true) { controller.haptics.heavyDeckKey(haptics); controller.deleteTape(tape.id) }
                            }
                        } else Row(Modifier.padding(top = 24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                            if (tape.songs.isNotEmpty()) DeskPill("Play the tape", true) { controller.haptics.heavyDeckKey(haptics); controller.playTape(tape); controller.editTape(null); controller.closeShelf() }
                            GlassCircleButton(AuraIcons.Trash.vector, "Throw the tape away", 48.dp, 20.dp, onClick = { controller.haptics.mechanicalClick(haptics); asking = true })
                        }
                    }
                }
            }
            val right = @Composable { modifier: Modifier ->
                Column(modifier) {
                    NameField(tape, controller)
                    Row(Modifier.padding(top = 6.dp, bottom = 4.dp)) {
                        DeskTab("On the tape", !adding) { controller.haptics.faderDetent(haptics); focus.clearFocus(); adding = false }
                        DeskTab("Add songs", adding) { controller.haptics.faderDetent(haptics); adding = true }
                    }
                    if (adding) AddSongs(tape, controller, haptics, Modifier.weight(1f)) else OnTheTape(tape, controller, haptics, Modifier.weight(1f)) { adding = true }
                }
            }
            if (across) Row(Modifier.fillMaxSize()) {
                left(Modifier.weight(0.54f).fillMaxHeight().padding(start = 28.dp, end = 14.dp), min(this@BoxWithConstraints.maxWidth * 0.54f - 42.dp, this@BoxWithConstraints.maxHeight * 0.80f))
                right(Modifier.weight(0.46f).fillMaxHeight().imePadding().padding(start = 14.dp, end = 28.dp, top = 18.dp))
            } else Column(Modifier.fillMaxSize().imePadding()) {
                // While typing the list needs the room more than the cassette does
                val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                if (!typing) left(Modifier.fillMaxWidth().padding(top = 64.dp), min(this@BoxWithConstraints.maxWidth * 0.76f, this@BoxWithConstraints.maxHeight * 0.52f))
                right(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp).padding(top = if (typing) 64.dp else 16.dp))
            }
            Text(
                "Done", Modifier.align(if (across) Alignment.TopStart else Alignment.TopEnd).padding(14.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))
                    .clickable(role = Role.Button, onClick = close).padding(horizontal = 22.dp, vertical = 12.dp),
                color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** The cassette with its label to write on, the pens, and the shells to choose from. */
@Composable
private fun Label(tape: Mixtape, wide: Dp, controller: AuraController, haptics: Boolean, pen: Int, onPen: (Int) -> Unit) {
    val now by rememberUpdatedState(tape)
    val color by rememberUpdatedState(Pens[pen].second)
    var line by remember { mutableStateOf<InkLine?>(null) }
    val focus = LocalFocusManager.current
    MixtapeFace(
        tape, wide,
        Modifier.semantics { contentDescription = "Label. Write on it with your finger" }.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val w = size.width.toFloat()
                if (!TapePaper.contains(down.position / w)) return@awaitEachGesture
                down.consume()
                focus.clearFocus()
                val points = ArrayList<Float>()
                fun add(p: Offset) {
                    val x = (p.x / w).coerceIn(TapePaper.left, TapePaper.right)
                    val y = (p.y / w).coerceIn(TapePaper.top, TapePaper.bottom)
                    val n = points.size
                    if (n >= 2 && abs(points[n - 2] - x) + abs(points[n - 1] - y) < 0.0022f) return
                    points += x; points += y
                    line = InkLine(color.toArgb(), points.toList())
                }
                add(down.position)
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    c.historical.forEach { add(it.position) }
                    add(c.position)
                    c.consume()
                    if (!c.pressed) break
                }
                line?.let { l -> (controller.uiState.value.tapeOnDesk ?: now).let { t -> controller.saveTape(t.copy(ink = t.ink + l)) } } // the latest one: two quick strokes can share a frame
                line = null
            }
        }, writing = line, hint = tape.ink.isEmpty() && line == null
    )
    Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Pens.forEachIndexed { i, (name, c) ->
            Box(
                Modifier.size(48.dp).semantics { contentDescription = "$name pen" }.selectable(i == pen, remember { MutableInteractionSource() }, null, role = Role.RadioButton) { onPen(i); controller.haptics.faderDetent(haptics) },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(if (i == pen) 34.dp else 28.dp).clip(CircleShape).background(c).border(if (i == pen) 3.dp else 1.dp, if (i == pen) Ink else Color.White.copy(alpha = 0.35f), CircleShape))
            }
        }
        Box(Modifier.width(10.dp))
        val some = tape.ink.isNotEmpty()
        Text(
            "Undo", Modifier.clip(CircleShape).clickable(some) { controller.haptics.mechanicalClick(haptics); controller.saveTape(tape.copy(ink = tape.ink.dropLast(1))) }.padding(horizontal = 14.dp, vertical = 13.dp),
            color = Ink.copy(alpha = if (some) 1f else 0.38f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold
        )
        Text(
            "Clear", Modifier.clip(CircleShape).clickable(some) { controller.haptics.mechanicalClick(haptics); controller.saveTape(tape.copy(ink = emptyList())) }.padding(horizontal = 14.dp, vertical = 13.dp),
            color = Ink.copy(alpha = if (some) 1f else 0.38f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold
        )
    }
    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        CassetteDesign.entries.forEach { d ->
            val on = d.id == tape.shell
            Box(
                Modifier.size(58.dp, 48.dp).semantics { contentDescription = "${d.title} cassette" }.selectable(on, remember { MutableInteractionSource() }, null, role = Role.RadioButton) {
                    controller.haptics.faderDetent(haptics); controller.saveTape(tape.copy(shell = d.id))
                }, contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(48.dp, 31.dp).clip(RoundedCornerShape(5.dp)).background(d.shell).border(if (on) 2.5.dp else 1.dp, if (on) Ink else Color.White.copy(alpha = 0.30f), RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(30.dp, 8.dp).background(d.accent))
                }
            }
        }
    }
}

@Composable
private fun NameField(tape: Mixtape, controller: AuraController) {
    var text by remember(tape.id) { mutableStateOf(tape.name) }
    val focus = LocalFocusManager.current
    BasicTextField(
        text, { v -> text = v.take(40).replace("\n", ""); if (text.isNotBlank()) controller.saveTape(tape.copy(name = text.trim())) },
        Modifier.fillMaxWidth().semantics { contentDescription = "Name of the tape" }.padding(start = 6.dp, end = 6.dp, top = 6.dp), singleLine = true,
        textStyle = TextStyle(color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold), cursorBrush = SolidColor(Ink),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { focus.clearFocus() },
        decorationBox = { field ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { if (text.isEmpty()) Text("Name it", color = InkSoft, fontSize = 28.sp, fontWeight = FontWeight.Bold); field() }
                AuraIcon(AuraIcons.Pencil, null, tint = InkSoft, size = 20.dp)
            }
        }
    )
}

@Composable
private fun DeskTab(label: String, on: Boolean, onClick: () -> Unit) {
    val ink by animateColorAsState(if (on) Ink else Ink.copy(alpha = 0.50f), tween(220), label = "tab")
    Text(
        label, Modifier.selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab, onClick = onClick).padding(start = 6.dp, end = 18.dp, top = 11.dp, bottom = 11.dp),
        color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold
    )
}

private val RowHeight = 66.dp

/** Both sides of the tape. The handle at the end of a row moves its song. */
@Composable
private fun OnTheTape(tape: Mixtape, controller: AuraController, haptics: Boolean, modifier: Modifier, onAdd: () -> Unit) {
    if (tape.songs.isEmpty()) {
        Column(modifier.fillMaxWidth().padding(6.dp)) {
            Text("Nothing on it yet.", color = InkSoft, fontSize = 17.sp)
            Box(Modifier.height(16.dp))
            DeskPill("Add songs", true, onAdd)
        }
        return
    }
    val now by rememberUpdatedState(tape)
    var held by remember { mutableStateOf<String?>(null) }
    var pull by remember { mutableFloatStateOf(0f) }
    val step = with(LocalDensity.current) { RowHeight.toPx() }
    val (a, b) = tape.sides
    LazyColumn(modifier.fillMaxWidth().softEnd(0.93f), contentPadding = PaddingValues(bottom = 40.dp)) {
        listOf("Side A" to a, "Side B" to b).forEach { (side, songs) ->
            if (songs.isNotEmpty()) item(side) {
                Row(Modifier.fillMaxWidth().animateItem().padding(start = 6.dp, end = 14.dp, top = 12.dp, bottom = 4.dp), Arrangement.SpaceBetween) {
                    Text(side, color = InkSoft, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(HeardMonth.words(songs.sumOf { it.duration }), color = InkSoft, fontSize = 15.sp)
                }
            }
            items(songs, key = { it.uri }) { t ->
                val mine = held == t.uri
                Box((if (mine) Modifier.zIndex(1f).graphicsLayer { translationY = pull; scaleX = 1.02f; scaleY = 1.02f } else Modifier.animateItem()).height(RowHeight)) {
                    SongRow(
                        t.title, t.artist, { controller.haptics.heavyDeckKey(haptics); controller.playTape(now, t) },
                        Modifier.background(if (mine) Color(0xFF3A322C) else Color.Transparent, RoundedCornerShape(12.dp)),
                        cover = { SongCover(controller, remember(t.uri) { t.asTrack() }, 50.dp) },
                        end = {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).clickable { controller.haptics.mechanicalClick(haptics); controller.saveTape(now.copy(songs = now.songs.filterNot { it.uri == t.uri })) },
                                contentAlignment = Alignment.Center
                            ) { AuraIcon(AuraIcons.Close, "Take ${t.title} off", tint = InkSoft, size = 18.dp) }
                            Column(
                                Modifier.size(44.dp, 48.dp).semantics { contentDescription = "Move ${t.title}" }.pointerInput(t.uri) {
                                    detectDragGestures(
                                        onDragStart = { held = t.uri; pull = 0f; controller.haptics.settingsLongPress(haptics) },
                                        onDragEnd = { held = null; controller.haptics.buttonReleaseTick(haptics) }, onDragCancel = { held = null }
                                    ) { change, by ->
                                        change.consume()
                                        pull += by.y
                                        val from = now.songs.indexOfFirst { it.uri == t.uri }
                                        val to = if (pull > step * 0.6f) from + 1 else if (pull < -step * 0.6f) from - 1 else from
                                        if (from >= 0 && to != from && to in now.songs.indices) {
                                            controller.saveTape(now.copy(songs = now.songs.toMutableList().apply { add(to, removeAt(from)) }))
                                            pull -= (to - from) * step
                                            controller.haptics.faderDetent(haptics)
                                        }
                                    }
                                }, Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally
                            ) { repeat(2) { Box(Modifier.size(20.dp, 2.5.dp).clip(CircleShape).background(InkSoft)) } }
                        }
                    )
                }
            }
        }
    }
}

/** Every song in the library, to search and to put on the tape with one tap. */
@Composable
private fun AddSongs(tape: Mixtape, controller: AuraController, haptics: Boolean, modifier: Modifier) {
    val library by controller.spotify.state.collectAsState()
    val focus = LocalFocusManager.current
    LaunchedEffect(library.isLoggedIn) { if (library.isLoggedIn) controller.spotify.loadEverySong() }
    if (!library.isLoggedIn) {
        Column(modifier.fillMaxWidth().padding(6.dp)) {
            Text("Connect your Spotify once, and every song from your playlists is here to put on a tape.", color = InkSoft, fontSize = 17.sp, lineHeight = 24.sp)
            Box(Modifier.height(16.dp))
            DeskPill("Connect", true) { controller.haptics.mechanicalClick(haptics); controller.openSettings(SettingsCategory.MUSIC) }
        }
        return
    }
    var query by remember { mutableStateOf("") }
    val all by produceState(emptyList<LibraryTrack>(), library.tracks) {
        value = withContext(Dispatchers.Default) { library.tracks.values.flatten().filter { it.uri.startsWith("spotify:track:") }.distinctBy { it.uri }.sortedByDescending { it.addedAt } }
    }
    val shown by produceState(emptyList<LibraryTrack>(), all, query) {
        val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
        value = if (words.isEmpty()) all else withContext(Dispatchers.Default) { all.filter { t -> val hay = "${t.title} ${t.artist} ${t.album}".lowercase(); words.all { it in hay } } }
    }
    val on = remember(tape.songs) { tape.songs.mapTo(HashSet()) { it.uri } }
    Column(modifier.fillMaxWidth()) {
        BasicTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics { contentDescription = "Search your songs" }, singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 17.sp), cursorBrush = SolidColor(Ink), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { focus.clearFocus() },
            decorationBox = { field ->
                Row(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f)).height(48.dp).padding(start = 18.dp, end = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    AuraIcon(AuraIcons.Search, null, tint = InkSoft, size = 20.dp)
                    Box(Modifier.weight(1f)) { if (query.isEmpty()) Text("Search your songs", color = InkSoft, fontSize = 17.sp); field() }
                    if (query.isNotEmpty()) Box(Modifier.size(40.dp).clip(CircleShape).clickable { query = "" }, contentAlignment = Alignment.Center) { AuraIcon(AuraIcons.Close, "Clear the search", tint = InkSoft, size = 16.dp) }
                }
            }
        )
        val busy = library.isLoading || library.loading.isNotEmpty()
        val full = tape.songs.size >= Mixtape.MAX
        val note = when {
            full -> "The tape is full. It holds ${Mixtape.MAX} songs."
            shown.isEmpty() && busy -> "Getting your songs"
            shown.isEmpty() && query.isNotBlank() -> "No song like that in your playlists"
            shown.isEmpty() -> "No songs in your Spotify yet"
            else -> null
        }
        if (note != null) Text(note, Modifier.padding(horizontal = 6.dp, vertical = 10.dp), color = InkSoft, fontSize = 16.sp)
        key(query) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth().softEnd(0.93f), contentPadding = PaddingValues(bottom = 40.dp)) {
                items(shown, key = { it.uri }) { t ->
                    val has = t.uri in on
                    SongRow(
                        t.title, t.artist, {
                            if (has) { controller.haptics.buttonReleaseTick(haptics); controller.saveTape(tape.copy(songs = tape.songs.filterNot { it.uri == t.uri })) }
                            else if (!full) { controller.haptics.deckSwitchThump(haptics); controller.saveTape(tape.copy(songs = tape.songs + t)) }
                        },
                        cover = { SongCover(controller, remember(t.uri) { t.asTrack() }, 50.dp) },
                        end = {
                            Box(Modifier.size(34.dp).clip(CircleShape).background(if (has) Ink else Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                AuraIcon(if (has) AuraIcons.Check else AuraIcons.Plus, if (has) "On the tape" else "Put on the tape", tint = if (has) Color(0xFF14120F) else Ink, size = 17.dp)
                            }
                        }
                    )
                }
            }
        }
    }
}
