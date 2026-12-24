package com.aura.foldmusic.ui.screens.settings

import com.aura.foldmusic.services.HeardMonth
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraMediaListenerService
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.RemoteProblem
import com.aura.foldmusic.services.SpotifyLibrary
import com.aura.foldmusic.services.SpotifyLibraryState
import com.aura.foldmusic.services.fingerprint
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons

private val musicApps = listOf(
    "Spotify" to "com.spotify.music",
    "Apple Music" to "com.apple.android.music",
    "YouTube Music" to "com.google.android.apps.youtube.music",
    "Samsung Music" to "com.sec.android.app.music"
)

@Composable
internal fun MusicPage(
    state: AuraUiState,
    controller: AuraController,
    onImportLocalAudio: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationListenerPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit
) {
    Box(Modifier.findable("spotify")) { ConnectCard(state, controller) }

    Group("Your playlists", "See and play your Spotify playlists, albums and Liked Songs inside Aura. Playing music works without this.") {
        Box(Modifier.findable("playlists")) { Playlists(controller) }
    }

    Group("Your listening", "Counted by Aura and kept only on this phone.") {
        val month by controller.stats.month.collectAsState()
        var asking by remember { mutableStateOf(false) }
        Column(Modifier.findable("listening")) {
            if (state.isCurrentlyUnfolded) ActionRow("See this month", if (month.isEmpty) "Just started" else "${HeardMonth.words(month.seconds)} in ${month.short}", AuraIcons.Record) { controller.closeSettings(); controller.showStats(true) }
            else Note(if (month.isEmpty) "Just started. Look under Extras, Listening on the iPod." else "${HeardMonth.words(month.seconds)} in ${month.short}. See it on the iPod under Extras, Listening.", Modifier.padding(horizontal = Edge, vertical = 8.dp))
            Line()
            if (asking) Confirm("Forget everything Aura counted, all months?", "Forget it", { asking = false }) { controller.stats.forget(); asking = false }
            else ActionRow("Start counting from zero", ending = null) { asking = true }
        }
    }

    Group("On this phone") {
        ActionRow("Add songs from this phone", "Play your own music files in Aura", AuraIcons.Folder, key = "files", ending = AuraIcons.Plus, onClick = onImportLocalAudio)
    }

    val installed = remember { musicApps.filter { controller.isAppInstalled(it.second) } }
    if (installed.isNotEmpty()) Group("Open a music app") {
        Column(Modifier.findable("apps")) {
            installed.forEachIndexed { i, (name, pkg) ->
                if (i > 0) Line()
                ActionRow(name, ending = AuraIcons.OpenOutside) { controller.launchMusicApp(pkg) }
            }
        }
    }

    More(setOf("permissions"), "What Aura can use") {
        Column(Modifier.findable("permissions")) {
            AccessRow("See what's playing", "Shows the song from Spotify and other apps", state.isNotificationAccessEnabled, onRequestNotificationListenerPermission)
            Line()
            AccessRow("Hear the beat", "Lets the edge lights move with the music", state.hasAudioPermission, onRequestAudioPermission)
            Line()
            AccessRow("Show over other apps", "For edge lights and lyrics outside Aura", state.canDrawOverlays, onRequestOverlayPermission)
        }
    }
}

@Composable
internal fun AccessRow(title: String, note: String, allowed: Boolean, onAllow: () -> Unit) {
    val kit = LocalKit.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Edge, vertical = 10.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(title)
            Note(note)
        }
        if (allowed) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AuraIcon(AuraIcons.Check, null, tint = kit.accent, size = 18.dp)
            Note("Allowed")
        } else PillButton("Allow", onClick = onAllow)
    }
}

/** One card, one button: it always does whatever is still missing. */
@Composable
private fun ConnectCard(state: AuraUiState, controller: AuraController) {
    val installed = remember(state.isNotificationAccessEnabled) { controller.isAppInstalled(AuraMediaListenerService.SPOTIFY_PACKAGE) }
    val access = state.isNotificationAccessEnabled
    val connected = state.isSpotifyConnected
    val (title, note, button) = when {
        connected -> Triple("Spotify is connected", listOfNotNull(state.currentTrack?.title, state.currentTrack?.artist?.takeIf { it.isNotBlank() }).joinToString(", "), "Open Spotify")
        !installed -> Triple("Get Spotify", "Install Spotify, then come back here. Other music apps work too.", "Install Spotify")
        !access -> Triple("Connect Spotify", "Turn on one switch for Aura and your music shows up here. No login needed.", "Connect")
        else -> Triple("Spotify is ready", "Press play here or in the Spotify app.", "Play Spotify")
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(horizontal = Edge).padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Paper.Raised).padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (connected) ArtThumb(state.currentArtwork, 56.dp)
            else Box(Modifier.size(56.dp).clip(CircleShape).background(Paper.Base), contentAlignment = Alignment.Center) {
                AuraIcon(AuraIcons.Connect, null, tint = LocalKit.current.accent, size = 28.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label(title, weight = FontWeight.SemiBold)
                Note(note, maxLines = 3)
            }
        }
        PillButton(button, Modifier.fillMaxWidth(), strong = !connected) {
            if (connected) controller.launchMusicApp(AuraMediaListenerService.SPOTIFY_PACKAGE) else controller.connectSpotify()
        }
        // Phones block this switch for apps that didn't come from an app store
        if (installed && !access) {
            Note("Is the switch grey or blocked? Open Aura's app info, tap the three dots at the top right, choose “Allow restricted settings”, then come back and tap Connect.")
            PillButton("Open app info", Modifier.fillMaxWidth(), strong = false) { controller.openAppInfo() }
        }
    }
}

@Composable
private fun Playlists(controller: AuraController) {
    val library by controller.spotify.state.collectAsState()
    var setup by rememberSaveable { mutableStateOf(false) }
    Column {
        if (library.isLoggedIn) {
            val found = listOf(library.playlists.size to "playlists", library.albums.size to "albums").filter { it.first > 0 }.joinToString(", ") { "${it.first} ${it.second}" }
            ActionRow("Open your library", found.ifEmpty { if (library.isLoading) "Loading" else null }, AuraIcons.Playlist) { controller.openLibrary() }
            Line()
            Control(controller, library)
            Line()
            library.lastStart?.let { Note("Last pick: $it", Modifier.padding(horizontal = Edge, vertical = 12.dp)); Line() }
            ActionRow("Log out", library.userName.takeIf { it.isNotBlank() }?.let { "Logged in as $it" }, ending = null) { controller.spotify.logOut() }
        } else {
            library.error?.let { Note(it, Modifier.padding(horizontal = Edge).padding(bottom = 10.dp), color = Paper.Ink) }
            if (!setup) ButtonsRow { PillButton("Set up playlists", Modifier.weight(1f), AuraIcons.Playlist) { setup = true } }
            AnimatedVisibility(setup, enter = expandVertically(spring(0.9f, 380f)) + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                SetupSteps(controller, library.clientId) { setup = false }
            }
        }
    }
}

/** Whether Spotify lets Aura like and queue songs, and the one thing that is missing when it doesn't. */
@Composable
private fun Control(controller: AuraController, library: SpotifyLibraryState) {
    LaunchedEffect(Unit) { controller.spotify.checkRemote() }
    val problem = library.remoteProblem
    Column(Modifier.padding(horizontal = Edge, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (problem) {
            null -> Note("Tap the heart to like a song. To add one to the queue, hold it in a list, or tap the + next to it on the iPod.")
            RemoteProblem.LOG_IN_AGAIN -> {
                Note("Log in once more, so Aura may like and queue songs for you.", color = Paper.Ink)
                PillButton("Log in to Spotify", Modifier.fillMaxWidth()) { controller.spotify.logIn(library.clientId) }
            }
            RemoteProblem.REGISTER -> {
                Note("One step is missing before Aura can like and queue songs. On Spotify's site, open your app, then Settings, Edit. Under “Android packages”, add these two and save.", color = Paper.Ink)
                AndroidApp()
                SpotifySite()
            }
            else -> Note(problem.words, color = Paper.Ink)
        }
        if (problem != null && problem != RemoteProblem.LOG_IN_AGAIN) PillButton("Try again", Modifier.fillMaxWidth(), strong = false) { controller.spotify.checkRemote() }
    }
}

@Composable
private fun SpotifySite() {
    val context = LocalContext.current
    PillButton("Open Spotify's site", glyph = AuraIcons.OpenOutside) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://developer.spotify.com/dashboard")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** What Spotify's site wants to know about Aura as an Android app. */
@Composable
private fun AndroidApp() {
    val context = LocalContext.current
    ToCopy("Package name", context.packageName)
    ToCopy("SHA-1 fingerprint", remember { fingerprint(context) })
}

@Composable
private fun ToCopy(name: String, value: String) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper.Raised).heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Note(name)
            Text(value, color = Paper.Ink, fontSize = 15.sp)
        }
        RoundButton(if (copied) AuraIcons.Check else AuraIcons.Copy, "Copy: $name", filled = false) {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(name, value))
            copied = true
        }
    }
}

@Composable
private fun SetupSteps(controller: AuraController, savedId: String, onHide: () -> Unit) {
    val kit = LocalKit.current
    val context = LocalContext.current
    val clipboard = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    var id by rememberSaveable { mutableStateOf(savedId) }
    val clean = id.trim()
    val valid = clean.matches(Regex("[0-9a-fA-F]{32}"))

    Column(Modifier.padding(horizontal = Edge)) {
        Note("You do this once and it's free, but your Spotify account needs to be Premium. It takes four steps.", Modifier.padding(bottom = 18.dp))

        Step(1, "Open Spotify's site", "Log in with your normal Spotify account.") {
            SpotifySite()
        }
        Step(2, "Tap “Create app”", "Any name and description will do. Tick “Web API” and “Android”. Paste each of these where the site asks for it, then save. The package name and fingerprint go under “Android packages”; if you don't see that yet, look in your app's Settings, Edit.") {
            ToCopy("Redirect URI", SpotifyLibrary.REDIRECT_URI)
            AndroidApp()
        }
        Step(3, "Copy the Client ID", "It's on your new app's page: a long line of letters and numbers.")
        Step(4, "Paste it here", null, last = true) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper.Raised).heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp)
            ) {
                BasicTextField(
                    id, { id = it.take(64) },
                    singleLine = true,
                    textStyle = TextStyle(color = Paper.Ink, fontSize = 16.sp),
                    cursorBrush = SolidColor(kit.accent),
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (valid) controller.spotify.logIn(clean) }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { field -> if (id.isEmpty()) Note("Client ID"); field() }
                )
                RoundButton(AuraIcons.Paste, "Paste", filled = false) {
                    id = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.take(64).orEmpty()
                }
            }
            if (clean.isNotEmpty() && !valid) Note("That doesn't look like a Client ID. It has exactly 32 letters and numbers.", color = Paper.Ink)
            PillButton("Log in to Spotify", Modifier.fillMaxWidth(), enabled = valid) { controller.spotify.logIn(clean) }
        }
        PillButton("Not now", Modifier.padding(top = 4.dp).fillMaxWidth(), strong = false, onClick = onHide)
    }
}

@Composable
private fun Step(number: Int, title: String, note: String?, last: Boolean = false, content: @Composable ColumnScope.() -> Unit = {}) {
    val kit = LocalKit.current
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = if (last) 12.dp else 24.dp)) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(kit.accent), contentAlignment = Alignment.Center) {
            Text("$number", color = kit.onAccent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label(title, weight = FontWeight.SemiBold)
                if (note != null) Note(note)
            }
            content()
        }
    }
}
