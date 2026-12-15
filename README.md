# Music — Local Music Player for Android

A full-featured, completely offline music player for the audio files already
stored on your phone. No account, no streaming, no internet permission.

**Package:** `com.localwave.player` · **Version:** 1.4.1 · **Min Android:** 8.0 (API 26) · **Target:** Android 15 (API 35)

## Features

### Library
- Automatic scan of the device music library through MediaStore
  (MP3, FLAC, AAC/M4A, OGG/Opus, WAV and anything else Android indexes as music)
- Home screen with library stats, **Shuffle all**, Recently played,
  Favourites, Most played and Recently added
- Browse by **Songs, Albums (grid), Artists, Folders and Playlists**
- Album art from embedded covers, with a generated placeholder when a file has none
- Full-text **search** across title, artist, album, folder and genre
  (Bengali and other Unicode names work)
- Sort songs by title, artist, album, date added, duration or year
- Option to hide short clips (voice notes / ringtones under 30 seconds)
- Pull the latest files in any time with the rescan button

### Playback
- Media3 **ExoPlayer + MediaSessionService** background playback
- Notification and lock-screen controls, headset / Bluetooth media buttons
- Audio-focus handling (pauses for calls, ducks for prompts) and
  pause-on-headphone-unplug
- Mini player + full Now Playing screen with seek bar and remaining time
- **Double-tap seek** like YouTube: double-tap the left side of the artwork
  to go back, the right side to jump forward (Off/5/10/15/30 seconds, in Settings)
- **Home-screen widgets**: a large player card and a compact bar, both with
  artwork, song title/artist and previous / play-pause / next controls
- **Shuffle, repeat off / all / one**, next / previous (restart-track behaviour)
- **Play queue**: view, jump to, reorder (↑/↓), remove, clear, play-next, add-to-queue
- **Sleep timer** (5–90 minutes) with live countdown
- **Playback speed** 0.5×–2×
- Device **volume slider**, system **equalizer** panel
- **Lyrics**: put a same-name `.lrc` file beside a song (e.g. `song.lrc` next to
  `song.mp3`) and lines highlight in time with playback
- Opens audio files from a file manager ("Open with Music")
- **Session restore**: kill the app and reopen it — your last queue, song and
  position come back paused, ready to resume
- **Continue listening**: the last 5 partially played songs on Home, each
  resuming where you paused; with the Settings option on, any partially
  played song resumes from its last position

### Organise
- **Playlists**: create, rename, delete, add/remove songs, reorder songs
- **Favourites** with one tap from the player or any song menu
- Recently played and most played are tracked on-device (SQLite database)
- Song menu: play, play next, add to queue/playlist, favourite, go to
  album/artist, share, full song details, delete from device
  (uses Android's system delete confirmation)

### Appearance & settings
- Material 3 with dynamic colour on Android 12+
- System / Light / Dark theme, remembered between launches
- Sort order and short-clip filter are remembered too

## Install the APK

1. Copy `Music-1.4.1-debug.apk` to your phone.
2. Tap it and allow "Install unknown apps" for your file manager if Android asks.
3. Open LocalWave and allow access to audio files (and notifications, so the
   playback controls can show).
4. Your songs appear automatically. If you copy new music later, tap the
   refresh icon to rescan.

> The delivered APK is a **debug build** signed with a debug key — perfect for
> installing on your own phone and testing. For Play Store distribution you
> would build a signed release bundle (see below).

## Build from source

Requirements: JDK 17, Android SDK platform 35 + build-tools 35.

```bash
# point Gradle at your SDK (or set ANDROID_HOME)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleRelease        # minified release APK (sign before distributing)
```

Open the folder in Android Studio (Hedgehog or newer) and press Run if you
prefer an IDE.

## Project structure

```
app/src/main/java/com/localwave/player/
├── MainActivity.kt          Navigation, permissions, song menus, dialogs
├── data/
│   ├── Models.kt            Song / Album / Artist / Folder, sorting
│   ├── MusicRepository.kt   MediaStore library scan
│   └── AppDatabase.kt       SQLite: playlists, favourites, play stats
├── playback/
│   ├── PlayerService.kt     MediaSessionService (background playback)
│   └── PlayerController.kt  MediaController, queue, sleep timer, speed
├── ui/
│   ├── MusicViewModel.kt    Library state, playlists, settings
│   ├── Screens.kt           Home, Songs, Albums, Artists, Folders,
│   │                        Playlists, Search, Settings
│   ├── NowPlaying.kt        Mini player, full player, lyrics, queue
│   └── Theme.kt             Material 3 / dynamic colour
└── util/Utils.kt            Duration/size formatting, .lrc parser
```

## Tech stack

Kotlin · Jetpack Compose (Material 3) · Media3 ExoPlayer + Session ·
SQLite · Coroutines/Flow

## Privacy

LocalWave has **no internet permission** and collects nothing. Playlists,
favourites and play counts live in a local SQLite database on the phone.
The only permissions are reading audio files, showing the playback
notification, running the foreground playback service, and opening the
system equalizer.
