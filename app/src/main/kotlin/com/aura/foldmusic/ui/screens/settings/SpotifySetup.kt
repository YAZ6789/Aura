package com.aura.foldmusic.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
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
import com.aura.foldmusic.services.SpotifyLibrary
import com.aura.foldmusic.services.fingerprint
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.aura.foldmusic.services.SpotifyAuth

/** What Spotify's site asks for, one step at a time. The place you are at is kept while you are away on the site. */
@Composable
internal fun SpotifySetup(controller: AuraController, onHide: () -> Unit) {
    var at by rememberSaveable { mutableIntStateOf(1) }
    val go = { step: Int -> at = step }
    Column(Modifier.padding(horizontal = Edge)) {
        Note("About two minutes, only once, and free. Your Spotify account needs to be Premium.", Modifier.padding(bottom = 12.dp))

        Step(1, at, "Log in on Spotify's developer site", go) {
            Note("Use your normal Spotify account, then come back here for the next step.")
            SpotifySite { go(2) }
        }
        Step(2, at, "Create an app there", go) {
            Note("Tap “Create app”. Copy these one after the other: your keyboard's clipboard keeps them all, so you can paste each one where it belongs. After the redirect URI, tap Add. Then accept the terms and tap Save.")
            ToCopy("App name", "Aura")
            ToCopy("App description", "My music player")
            ToCopy("Redirect URI", SpotifyLibrary.REDIRECT_URI)
            PillButton("Saved, next step", Modifier.fillMaxWidth()) { go(3) }
        }
        Step(3, at, "Let this phone in", go) {
            Note("On your new app's page, tap Basic Information, then Edit. Paste these two under “Android packages”, tap Add, then Save. With them, Aura can like and queue songs.")
            AndroidApp()
            PillButton("Saved, next step", Modifier.fillMaxWidth()) { go(4) }
        }
        Step(4, at, "Bring the Client ID here", go) { ClientId(controller) }
        PillButton("Not now", Modifier.padding(top = 12.dp).fillMaxWidth(), strong = false, onClick = onHide)
    }
}

/** The last step. When the right thing was copied, one tap pastes it and logs in. */
@Composable
private fun ClientId(controller: AuraController) {
    val clipboard = LocalContext.current.getSystemService(ClipboardManager::class.java)
    var id by rememberSaveable { mutableStateOf("") }
    val valid = SpotifyAuth.looksLikeClientId(id.trim())
    Note("Copy the Client ID on your app's page: 32 letters and numbers. Not the client secret, Aura never needs that one.")
    BasicTextField(
        id, { id = it.take(64) },
        singleLine = true,
        textStyle = TextStyle(color = Paper.Ink, fontSize = 16.sp),
        cursorBrush = SolidColor(LocalKit.current.accent),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (valid) controller.spotify.logIn(id) }),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper.Raised),
        decorationBox = { field ->
            Box(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) { if (id.isEmpty()) Note("Client ID"); field() }
        }
    )
    if (id.isNotBlank() && !valid) Note("That isn't a Client ID. It has exactly 32 letters and numbers.", color = Paper.Ink)
    PillButton(if (valid) "Log in to Spotify" else "Paste and log in", Modifier.fillMaxWidth(), AuraIcons.Paste.takeIf { !valid }) {
        if (!valid) id = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()?.take(64).orEmpty()
        if (SpotifyAuth.looksLikeClientId(id.trim())) controller.spotify.logIn(id)
    }
}

@Composable
internal fun SpotifySite(onOpened: () -> Unit = {}) {
    val context = LocalContext.current
    PillButton("Open Spotify's site", Modifier.fillMaxWidth(), AuraIcons.OpenOutside) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://developer.spotify.com/dashboard")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onSuccess { onOpened() }
    }
}

/** What Spotify's site wants to know about Aura as an Android app. */
@Composable
internal fun AndroidApp() {
    val context = LocalContext.current
    ToCopy("Package name", context.packageName)
    ToCopy("SHA1 fingerprint", remember { fingerprint(context) })
}

@Composable
private fun ToCopy(name: String, value: String) {
    val context = LocalContext.current
    var copied by rememberSaveable { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper.Raised).heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Note(name)
            Text(value, color = Paper.Ink, fontSize = 15.sp)
        }
        PillButton(if (copied) "Copied" else "Copy", Modifier.semantics { contentDescription = "Copy: $name" }, if (copied) AuraIcons.Check else AuraIcons.Copy, strong = false) {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(name, value))
            copied = true
        }
    }
}

/** One step. Only the one you are [at] is open; the ones before it are ticked off, and a tap opens any of them. */
@Composable
private fun Step(number: Int, at: Int, title: String, onOpen: (Int) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val kit = LocalKit.current
    val open = number == at
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(enabled = !open) { kit.tap(); onOpen(number) }.heightIn(min = 56.dp)
        ) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).then(if (number <= at) Modifier.background(kit.accent) else Modifier.border(1.5.dp, Paper.Soft, CircleShape)),
                contentAlignment = Alignment.Center
            ) {
                if (number < at) AuraIcon(AuraIcons.Check, "Done", tint = kit.onAccent, size = 18.dp)
                else Text("$number", color = if (open) kit.onAccent else Paper.Soft, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Label(title, color = if (open) Paper.Ink else Paper.Soft, weight = FontWeight.SemiBold)
        }
        AnimatedVisibility(open, enter = expandVertically(spring(0.9f, 380f)) + fadeIn(), exit = shrinkVertically(spring(0.9f, 380f)) + fadeOut()) {
            Column(Modifier.padding(start = 48.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}
