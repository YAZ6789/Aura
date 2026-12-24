package com.aura.foldmusic.ui.screens

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.models.ColorMix
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.screens.settings.AboutPage
import com.aura.foldmusic.ui.screens.settings.ActionRow
import com.aura.foldmusic.ui.screens.settings.ArtThumb
import com.aura.foldmusic.ui.screens.settings.BatteryPage
import com.aura.foldmusic.ui.screens.settings.ColorsPage
import com.aura.foldmusic.ui.screens.settings.Edge
import com.aura.foldmusic.ui.screens.settings.Findable
import com.aura.foldmusic.ui.screens.settings.Group
import com.aura.foldmusic.ui.screens.settings.InnerPage
import com.aura.foldmusic.ui.screens.settings.Label
import com.aura.foldmusic.ui.screens.settings.LightsHeader
import com.aura.foldmusic.ui.screens.settings.LightsPage
import com.aura.foldmusic.ui.screens.settings.Line
import com.aura.foldmusic.ui.screens.settings.LocalKit
import com.aura.foldmusic.ui.screens.settings.LocalPageScroll
import com.aura.foldmusic.ui.screens.settings.LyricsPage
import com.aura.foldmusic.ui.screens.settings.MixEditor
import com.aura.foldmusic.ui.screens.settings.MusicPage
import com.aura.foldmusic.ui.screens.settings.Note
import com.aura.foldmusic.ui.screens.settings.OuterPage
import com.aura.foldmusic.ui.screens.settings.PageScroll
import com.aura.foldmusic.ui.screens.settings.Paper
import com.aura.foldmusic.ui.screens.settings.PermissionsPage
import com.aura.foldmusic.ui.screens.settings.PlayerPage
import com.aura.foldmusic.ui.screens.settings.RoundButton
import com.aura.foldmusic.ui.screens.settings.SettingsIndex
import com.aura.foldmusic.ui.screens.settings.SoundPage
import com.aura.foldmusic.ui.screens.settings.TentPage
import com.aura.foldmusic.ui.screens.settings.Title
import com.aura.foldmusic.ui.screens.settings.WallpapersPage
import com.aura.foldmusic.ui.screens.settings.WidgetsPage
import com.aura.foldmusic.ui.screens.settings.glyph
import com.aura.foldmusic.ui.screens.settings.path
import com.aura.foldmusic.ui.screens.settings.rememberKit
import com.aura.foldmusic.ui.screens.settings.status
import com.aura.foldmusic.versionOf
import kotlinx.coroutines.launch

/** Where you are: the list, a category, a page inside one, or the mix editor inside Colors. */
private data class Spot(val category: SettingsCategory?, val editor: Boolean, val depth: Int)

/**
 * Settings: a short list that says what everything is set to, a search that understands plain words, and one calm
 * page per topic. On wide windows the list stays on the left and the page opens beside it.
 */
@Composable
fun AuraSettingsHubView(
    state: AuraUiState,
    controller: AuraController,
    onImportLocalAudio: () -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onImportLrcFile: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationListenerPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var found by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ColorMix?>(null) }
    val kit = rememberKit(state, controller, found)

    val category = state.selectedSettingsCategory
    // Where Settings came up: on the page of the player that was held, for one
    val start = remember { category }
    // The pages that led here one after the other. A page can be opened from another than the one it lies in
    var trail by remember { mutableStateOf(emptyList<SettingsCategory>()) }
    val parent = trail.lastOrNull() ?: category?.within
    val inEditor = editorOpen && category == SettingsCategory.COLORS
    fun spot(c: SettingsCategory?) = Spot(c, inEditor, if (c == null) 0 else (trail.firstOrNull() ?: c).depth + trail.size + if (inEditor) 1 else 0)
    fun open(c: SettingsCategory?, key: String? = null, path: List<SettingsCategory> = emptyList()) {
        found = key?.let { SettingsIndex.landing(it, state.glowSettings) }
        trail = path
        editorOpen = false
        controller.selectSettingsCategory(c)
    }

    fun back() {
        if (inEditor) editorOpen = false else open(parent, path = trail.dropLast(1))
    }

    @Composable
    fun Page(spot: Spot, showBack: Boolean) {
        val c = spot.category ?: return
        val further = { next: SettingsCategory -> open(next, path = trail + c) }
        PageFrame(
            over = c.within?.title,
            title = if (spot.editor) (if (editing == null) "New mix" else "Edit mix") else c.title,
            onBack = if (showBack || spot.depth > 1) ::back else null,
            onClose = onClose,
            header = { if (c == SettingsCategory.EDGE_LIGHTING) LightsHeader(state) }
        ) {
            if (spot.editor) MixEditor(state, controller, editing) { editorOpen = false }
            else when (c) {
                SettingsCategory.MUSIC -> MusicPage(state, controller, onImportLocalAudio)
                SettingsCategory.INNER_SCREEN -> InnerPage(state, controller, further)
                SettingsCategory.OUTER_SCREEN -> OuterPage(state, controller, further)
                SettingsCategory.COLORS -> ColorsPage(state, controller) { mix -> editing = mix; editorOpen = true }
                SettingsCategory.WALLPAPERS -> WallpapersPage(state, controller, onPickCustomWallpaper)
                SettingsCategory.TENT -> TentPage(state, controller)
                SettingsCategory.EDGE_LIGHTING -> LightsPage(state, controller, further, onRequestOverlayPermission, onRequestAudioPermission)
                SettingsCategory.LYRICS -> LyricsPage(state, controller, onImportLrcFile, onRequestOverlayPermission)
                SettingsCategory.SOUND -> SoundPage(state, controller)
                SettingsCategory.BATTERY -> BatteryPage(state, controller)
                SettingsCategory.PERMISSIONS -> PermissionsPage(state, controller, onRequestOverlayPermission, onRequestNotificationListenerPermission, onRequestAudioPermission)
                SettingsCategory.ABOUT -> AboutPage(state, controller)
                SettingsCategory.WIDGETS -> WidgetsPage(state, controller)
                SettingsCategory.INNER_RECORD, SettingsCategory.INNER_ITUNES, SettingsCategory.INNER_TAPE, SettingsCategory.INNER_PLAYER,
                SettingsCategory.OUTER_RECORD, SettingsCategory.OUTER_IPOD, SettingsCategory.OUTER_TAPE, SettingsCategory.OUTER_MINI -> PlayerPage(c, state, controller, further)
            }
            // Whoever held a player is on its page at once; this leads to everything else
            if (showBack && !spot.editor && c == start && c.within != null) Group {
                Line()
                ActionRow("All settings", "Screens, music, edge lights, battery and more", AuraIcons.Sliders) { open(null) }
            }
        }
    }

    CompositionLocalProvider(LocalKit provides kit) {
        BoxWithConstraints(modifier.fillMaxSize().background(Paper.Base).pointerInput(Unit) {}.imePadding()) {
            val wide = maxWidth > 700.dp
            val listWidth = maxWidth * 0.40f
            if (wide) {
                val shown = category ?: SettingsCategory.entries.first()
                predictiveBack(true) { if (inEditor || (parent != null && category != start)) back() else onClose() }
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.width(listWidth).fillMaxHeight()) { Home(state, query, { query = it }, shown.top, null) { c, k -> open(c, k) } }
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Paper.Line))
                    Box(Modifier.weight(1f).fillMaxHeight()) { Pages(spot(shown)) { Page(it, false) } }
                }
            } else {
                val pull = predictiveBack(true) { if (inEditor || (category != null && category != start)) back() else onClose() }
                Pages(
                    spot(category),
                    Modifier.graphicsLayer {
                        translationX = pull() * 56.dp.toPx()
                        alpha = 1f - pull() * 0.25f
                    }
                ) { spot ->
                    if (spot.category == null) Home(state, query, { query = it }, null, onClose) { c, k -> open(c, k) } else Page(spot, true)
                }
            }
        }
    }
}

/** Follows the back gesture with the page, then lets go. Returns how far it is pulled. */
@Composable
private fun predictiveBack(enabled: Boolean, onBack: () -> Unit): () -> Float {
    val pull = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { pull.snapTo(it.progress) }
            onBack()
        } finally {
            scope.launch { pull.animateTo(0f, spring(0.9f, 500f)) }
        }
    }
    return { pull.value }
}

/** Deeper slides in from the right, back slides in from the left. */
@Composable
private fun Pages(spot: Spot, modifier: Modifier = Modifier, content: @Composable (Spot) -> Unit) {
    AnimatedContent(
        spot,
        modifier.fillMaxSize(),
        transitionSpec = {
            val way = if (targetState.depth == initialState.depth) 0 else if (targetState.depth > initialState.depth) 1 else -1
            val move = spring<IntOffset>(0.86f, 420f)
            (slideInHorizontally(move) { way * it / 4 } + fadeIn(tween(220, 40))) togetherWith
                (slideOutHorizontally(move) { -way * it / 6 } + fadeOut(tween(130)))
        },
        label = "settings"
    ) { content(it) }
}

/** Content melts away under the title instead of being cut off. */
private fun Modifier.fadingTop(scroll: ScrollState) = drawWithContent {
    drawContent()
    val h = 20.dp.toPx()
    val a = (scroll.value / h).coerceIn(0f, 1f)
    if (a > 0f) drawRect(Brush.verticalGradient(listOf(Paper.Base.copy(alpha = a), Paper.Base.copy(alpha = 0f)), endY = h), size = Size(size.width, h))
}

@Composable
private fun PageFrame(over: String?, title: String, onBack: (() -> Unit)?, onClose: () -> Unit, header: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val page = remember(scroll) { PageScroll(scroll) }
    Column(Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().padding(start = if (onBack != null) 16.dp else Edge, end = 16.dp, top = 16.dp, bottom = 12.dp).heightIn(min = 48.dp)
        ) {
            if (onBack != null) RoundButton(AuraIcons.Back, "Back", onClick = onBack)
            Column(Modifier.weight(1f)) {
                if (over != null) Note(over, maxLines = 1)
                Title(title)
            }
            RoundButton(AuraIcons.Close, "Close settings", filled = false, onClick = onClose)
        }
        header()
        Column(Modifier.weight(1f).fillMaxWidth().fadingTop(scroll).verticalScroll(scroll).onGloballyPositioned { page.content = it }) {
            CompositionLocalProvider(LocalPageScroll provides page) { content() }
            Spacer(Modifier.height(56.dp))
        }
    }
}

@Composable
private fun Home(
    state: AuraUiState,
    query: String,
    onQuery: (String) -> Unit,
    current: SettingsCategory?,
    onClose: (() -> Unit)?,
    onOpen: (SettingsCategory, String?) -> Unit
) {
    val kit = LocalKit.current
    val focus = LocalFocusManager.current
    val library by kit.controller.spotify.state.collectAsState()
    val context = LocalContext.current
    val version = remember { versionOf(context) }
    // The report is only there when something did go wrong
    val results = remember(query) { SettingsIndex.search(query).filter { it.key != "report" || TroubleLog.report(context) != null } }
    Column(Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = Edge, end = 16.dp, top = 16.dp, bottom = 12.dp).height(48.dp)
        ) {
            Title("Settings", Modifier.weight(1f))
            if (onClose != null) RoundButton(AuraIcons.Close, "Close settings", filled = false, onClick = onClose)
        }
        val scroll = rememberScrollState()
        Column(Modifier.weight(1f).fillMaxWidth().fadingTop(scroll).verticalScroll(scroll)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = Edge).padding(bottom = 18.dp)) {
                ArtThumb(state.currentArtwork, 52.dp)
                Column(Modifier.weight(1f)) {
                    val track = state.currentTrack
                    Label(track?.title ?: "Nothing playing", maxLines = 1)
                    Note(track?.artist?.takeIf { it.isNotBlank() } ?: "Play a song in any music app", maxLines = 1)
                }
            }
            SearchField(query, onQuery)
            if (query.isBlank()) SettingsCategory.entries.filter { it.within == null }.groupBy { it.isScreen }.forEach { (screens, pages) ->
                Group(if (screens) "Your screens" else "All of Aura") {
                    pages.forEachIndexed { i, c ->
                        if (i > 0) Line(inset = 68.dp)
                        HomeRow(c, c.title, c.status(state, library.isLoggedIn, version), c == current) { onOpen(c, null) }
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
                results.forEachIndexed { i, r: Findable ->
                    if (i > 0) Line(inset = 68.dp)
                    key(r.key) { HomeRow(r.category, r.title, r.category.path, false) { focus.clearFocus(); onOpen(r.category, r.key) } }
                }
                if (results.isEmpty()) Note("Nothing called “${query.trim()}”. Try a simpler word, like “lyrics” or “battery”.", Modifier.padding(horizontal = Edge, vertical = 20.dp))
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun HomeRow(category: SettingsCategory, title: String, note: String, selected: Boolean, onClick: () -> Unit) {
    val kit = LocalKit.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxWidth().background(if (selected) Paper.Raised else Color.Transparent)
            .clickable { kit.tap(); onClick() }.heightIn(min = 66.dp).padding(horizontal = Edge, vertical = 10.dp)
    ) {
        AuraIcon(category.glyph, null, tint = Paper.Ink, accent = kit.accent, size = 26.dp)
        Column(Modifier.weight(1f)) {
            Label(title, maxLines = 1, weight = FontWeight.Medium)
            Note(note, maxLines = 1)
        }
        AuraIcon(AuraIcons.Chevron, null, tint = Paper.Soft, size = 16.dp)
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val kit = LocalKit.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = Edge).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Paper.Raised).height(54.dp).padding(start = 16.dp, end = 3.dp)
    ) {
        AuraIcon(AuraIcons.Search, null, tint = Paper.Soft, size = 22.dp)
        BasicTextField(
            query, onQuery,
            singleLine = true,
            textStyle = TextStyle(color = Paper.Ink, fontSize = 17.sp),
            cursorBrush = SolidColor(kit.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Search settings" },
            decorationBox = { field -> Box { if (query.isEmpty()) Label("Search", color = Paper.Soft); field() } }
        )
        if (query.isNotEmpty()) RoundButton(AuraIcons.Close, "Clear search", filled = false) { onQuery("") }
    }
}
