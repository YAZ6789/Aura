# Aura

A music player for the Galaxy Z Fold 8 that turns the phone into the players you grew up with. Close it, and it is an iPod, a record player or a tape deck. Open it, and each of them has a big version: a record player with lyrics, the old iTunes, a boombox. And light runs around the edge of the screen in time with the music.

Aura plays through the Spotify app on your phone. It also shows and controls what Apple Music, YouTube Music, Samsung Music and other players are playing, and it plays your own music files.

<p align="center">
  <img src="docs/ipod.webp" width="24%" alt="An iPod nano with a song playing">
  <img src="docs/vinyl.webp" width="24%" alt="A record player, the arm on the record">
  <img src="docs/tape.webp" width="24%" alt="A tape player with a handwritten label">
  <img src="docs/mini.webp" width="24%" alt="The mini player with edge lights">
</p>
<p align="center">
  <img src="docs/player.webp" width="49%" alt="The open phone: cover, lyrics and light around the edge">
  <img src="docs/covers.webp" width="49%" alt="Your covers, out of the sleeve of the record player">
</p>
<p align="center">
  <img src="docs/itunes.webp" width="49%" alt="iTunes as it used to look, with the covers beside the songs">
  <img src="docs/boombox.webp" width="49%" alt="A boombox with the tape in its door">
</p>
<p align="center">
  <img src="docs/mixtape.webp" width="49%" alt="Making a mixtape and writing on its label">
  <img src="docs/half.webp" width="31%" alt="Tent mode, with a record player on the lower half">
</p>

## What it does

**Phone closed**
- **iPod:** six models, from the first one of 2001 to the nano, with a wheel that really turns, plus games, a song quiz and your listening stats.
- **Record player:** lift the arm, slide the record into its sleeve and flick through your covers. The one you stop at comes out and plays by itself, or pull one out by hand. Five designs, four kinds of buttons, and pressings in the album's colors.
- **Tape player:** six designs with real reels, and mixtapes with labels you write by hand.
- **Mini player:** the big player made small, with its own background and edge lights. Tap the artist or the album to go there, or look through your playlists and search.
- Swipe up from the bottom edge and rest there to change players. The colors and designs of each one lie under its card; for the iPod, first the model and then its colors. Hold a quiet part of a player and its own settings open.

**Phone open**
- Every player has an inner screen of its own: the iPod opens to iTunes, the record player to a big one, the tape player to a boombox whose speakers jump with the beat, and the mini player to the big player. The same swipe up changes them, and Settings can keep one of them as the default.
- **iTunes**, silver or dark: the covers beside your songs, how often you played each and when last, a Top 25 that fills itself, lyrics if you want them, and a visualizer. An iPod can be brought up in its dock.
- **The inner record player** has pages beside the record: swipe between the lyrics, the playlist and more albums. Slide the record into its sleeve and all your covers come out of it: albums, playlists and mixtapes. Pick one and close the phone, or play it there.
- Lyrics that follow the song, Up Next, a page about the artist, and your month of listening as a record sleeve.
- **Settings** has a page for the inner screen, one for the outer screen and one for tent mode. Each player has its own page there, and everything else is about all of Aura.
- **Tent mode:** half open, it stands on the table as a record player, a tape player or a night clock.

**Edge lights**
- Twelve patterns that follow the beat, the bass, the voice or the words and notes that stand out, also over other apps if you like. The record player, iTunes and the boombox can each have a light of their own that suits them.

## What you need

- A Galaxy Z Fold 8. Other foldables with Android 13 or newer may work, but nobody has tried.
- The Spotify app. For playlists, likes and the queue, Spotify Premium.

## Install

1. Get the newest APK from the Releases page and open it on the phone.
2. Open Aura, go to **Settings > Spotify and music**, tap **Connect** and turn on the one switch for Aura.
3. If that switch is grey, open Aura's app info, tap the three dots at the top right, choose **Allow restricted settings**, and try again. Android does this to apps that don't come from a store.

That is enough to play and control music.

## Playlists, likes and the queue

Spotify lets a private app like this one in only through an app of your own on its developer site. That takes about two minutes, once, and is free. In Aura, tap **Settings > Spotify and music > Set up playlists**. It goes one step at a time and has a Copy button for everything the site asks for:

| Spotify asks for | You paste |
|---|---|
| Redirect URI | `aura-fold-music://spotify-login` |
| Android package name | `com.aura.foldmusic` |
| Package SHA1 fingerprint | shown in Aura, because it belongs to the key your copy was signed with |

At the end you paste the **Client ID** into Aura and log in. Aura never asks for the client secret.

## Build it yourself

You need JDK 21 and the Android SDK (platform 36).

```bash
./gradlew assembleRelease
```

The APK is in `app/build/outputs/apk/release/`.

**Your own values** go into `local.properties`, which git leaves alone. Copy `local.properties.example` to start:
- `spotify.clientId`: your own build then skips the setup and only asks you to log in. Add `-Pshared` to the command when you build one for other people, and it stays out.
- `release.keystore` and the lines below it: a release key of your own. Without one, the debug key of your computer signs.

To make a release key, outside this folder:

```bash
keytool -genkeypair -v -keystore ~/aura-release.jks -alias aura -keyalg RSA -keysize 4096 -validity 10000
```

Keep that file and its password safe: Android only installs an update that was signed with the same key.

**Changing the key of a phone that already has Aura**
1. In the old Aura: **Settings > About Aura > Back up**, and keep the file somewhere outside the app.
2. Uninstall the old Aura and install the new one.
3. **Settings > About Aura > Restore**, then log in to Spotify.
4. Add the new fingerprint on Spotify's site. The old one can stay next to it.

## Privacy

Aura has no server, no ads and no tracking. Your listening is counted on the phone and stays there. The microphone permission is only for hearing the music the phone plays, so the lights can follow it; nothing is recorded. The internet is used for Spotify, for covers and artist pages (Spotify, Apple's iTunes Search), for lyrics (LRCLIB, lyrics.ovh) and for the wallpaper photos (Unsplash).

## Thanks

- [Spotify Android SDK](https://github.com/spotify/android-sdk), Apache 2.0
- [LRCLIB](https://lrclib.net) for synced lyrics
- Photos in the pictures and wallpapers from [Unsplash](https://unsplash.com)

Aura is a hobby project. It is not made or approved by Spotify, Apple or Samsung, whose names belong to them.
