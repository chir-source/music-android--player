# Music — Local Music Player for Android

A full-featured, completely offline music player for the audio files already
stored on your phone. No account, no streaming, no internet permission.

**Package:** `com.localwave.player` · **Version:** 2.0.32 (build 78) · **Min Android:** 8.0 (API 26) · **Target:** Android 15 (API 35)

## Screenshots

| Now Playing | Home | Playlists |
|---|---|---|
| ![Now Playing screen with dynamic cover-art colour](docs/screenshots/now-playing.jpg) | ![Home screen with Continue listening, Recently played and Liked songs](docs/screenshots/home.jpg) | ![Playlists grid with Liked, Most played and Recently played collages](docs/screenshots/playlists.jpg) |
| **Queue** | **Settings** | **Widgets** |
| ![Play queue showing Playing from, Now playing and Next up](docs/screenshots/queue.jpg) | ![Organised Settings with Dynamic colour theme](docs/screenshots/settings.jpg) | ![Colourful semi-transparent home-screen widgets](docs/screenshots/widgets.jpg) |

*Screenshots use fictional test songs and original artwork.*

## Features

### Library
- Automatic scan of the device music library through MediaStore
  (MP3, FLAC, AAC/M4A, OGG/Opus, WAV and anything else Android indexes as music)
- Home screen with library stats, **Shuffle all**, Recently played,
  Favourites, Most played and Recently added
- Browse by **Songs, Albums (grid), Artists, Folders and Playlists (grid)**;
  swipe left/right to move between tabs, or use the bottom bar
- Each song shows its own embedded cover art (songs sharing an album
  tag still show their different covers), with shared album art and a
  generated placeholder as fallbacks
- Full-text **search** across title, artist, album, folder and genre
  (Bengali and other Unicode names work); the keyboard opens automatically
  when you tap the search icon
- Sort songs by title, artist, album, date added, duration or year
- Option to hide short clips (voice notes / ringtones under 30 seconds)
- Pull the latest files in any time with the rescan button
- **Add a whole folder, album or artist to a playlist**: use the
  **Add all to playlist** button on its screen, or the ⋮ menu on its
  row/card; songs already in the chosen playlist are skipped and the
  app tells you how many were added
- **Batch select**: long-press a song in Songs, a folder, album,
  artist or Search to select many songs (checkboxes, Select all,
  Clear; Back exits), then add them to a playlist or the queue,
  play them next, favourite them, or delete them from the device.
  Inside a playlist, swipe left to remove a song, swipe right to
  delete it from the device, and hold-drag to reorder
- **Import / Export playlists** as .m3u files from the Playlists screen
  (import matches songs already on the phone by path, filename, then
  title and artist, and reports anything it could not find)

### Playback
- Media3 **ExoPlayer + MediaSessionService** background playback
- Notification and lock-screen controls, headset / Bluetooth media buttons
- Audio-focus handling (pauses for calls, ducks for prompts) and
  pause-on-headphone-unplug
- Mini player + full Now Playing screen with seek bar and remaining time;
  **every screen's background takes a dynamic colour from the current
  song's cover art** — Home, Songs, Albums, Artists, Folders, Playlists,
  Search, Queue and Settings included — rich and clearly coloured like
  YouTube Music (deep behind white text in dark appearance, bright
  behind black text in light), smoothly changing from song to song;
  songs with no cover art keep the plain theme background
- **Slide down anywhere** on the player screen to minimise it back to the
  mini player, and **slide up anywhere** to open the queue — no extra
  button needed (Settings → Playback → Slide player up / down, on by
  default; the down arrow and queue icon remain). Opening, minimising and changing
  songs animate smoothly — the player rises from / sinks back to the
  mini player and covers slide in the direction of the swipe
- **Swipe the artwork** like YouTube Music: at rest only the current
  cover shows, fully, with side margins; dragging pulls the
  previous/next cover in from the edge, both moving together with a
  small gap — release to settle on the next/previous song, or let go
  early to snap back (toggle in Settings → Playback, on by default);
  swipe up on the mini player (or tap it) to expand the full player
- Deleting a song from the device removes it from every list at once
- **Double-tap seek** like YouTube: double-tap the left side of the artwork
  to go back, the right side to jump forward (Off/5/10/15/30 seconds, in Settings)
- **Home-screen widgets**: large, compact and 2×1 sizes with a colourful
  semi-transparent background, artwork, song title/artist and playback
  controls (the large widget also has favourite, shuffle and repeat
  when it is wide enough); widgets adapt to the size each launcher
  gives them, so controls never clip on narrower grids, and widget
  icons follow the player theme / Dynamic cover colour
- **Shuffle, repeat off / all / one**, next / previous (restart-track behaviour)
- **Play queue**: "Playing from" shows where the queue came from
  (playlist, album, artist, folder, Liked/Most/Recent, Songs, Search);
  Now playing pinned at the top, then Next up (hold-drag to reorder,
  swipe sideways to delete with Undo, Move up/down and Play next in
  each song's menu), then Played earlier. **Save as playlist** saves
  the whole queue in order, **Shuffle next up** shuffles only the
  upcoming songs, and adding a song already in the queue asks first.
  Song menu **Play only this song** plays one song alone.
- **Smart continue** (Settings → Playback, off by default): when the
  queue ends, continue with songs by the same artist, album or folder
- Liked / Most played / Recently played and Album / Artist / Folder
  screens have one compact action line (Play all, Export or Add to
  playlist, Shuffle)
- **Dynamic colour theme** follows the current song's cover: progress
  bar, switches and selected icons use the cover's colour family,
  lighter/brighter for contrast — not the wallpaper colour
- **Sleep timer** (5–90 minutes) with live countdown and gentle volume
  fade-out in the last minute
- **Crossfade** (Settings → Playback, Off/2/4/6 seconds, off by default):
  each song fades out at the end and the next fades in
- **Playback speed** 0.5×–2×
- Device **volume slider** (Settings → Playback → Volume slider on
  player; turn it off and a two-line song name fits without the
  player screen scrolling), system **equalizer** panel
- **Lyrics**: put a same-name `.lrc` file beside a song (e.g. `song.lrc` next to
  `song.mp3`) and lines highlight and auto-scroll in time with playback;
  tap a line to jump to it
- Opens audio files from a file manager ("Open with Music")
- **Session restore**: kill the app and reopen it — your last queue, song and
  position come back paused, ready to resume
- **Continue listening**: the last 5 partially played songs on Home, each
  resuming where you paused; with the Settings option on, any partially
  played song resumes from its last position

### Organise
- **Playlists**: create, rename, delete, add/remove songs, reorder songs,
  import/export any playlist (including Liked) as an .m3u file.
  Playlist cards show a 2×2 cover collage of their first four songs,
  and every card (including Liked / Most played / Recently played)
  can be hold-dragged to a new position in the grid
- **Smart playlists**: Liked songs, Most played and Recently played
  (top 50), automatic from your on-device play history, with the
  heart / trending / history sign as a badge over their collage
- **Duplicate finder** (Settings → Library): groups the same song saved
  more than once; you choose which copies to delete, nothing is automatic
- **Folders**: Play all / Shuffle buttons on every folder
- **Favourites** with one tap from the player or any song menu
- Recently played and most played are tracked on-device (SQLite database)
- Song menu: play only this song, play next, add to queue/playlist, favourite, go to
  album/artist, share, full song details, delete from device
  (uses Android's system delete confirmation)

### Appearance & settings
- Material 3 with dynamic colour on Android 12+, plus colour themes
  (Purple, Teal, Sunset, Rose, Ocean, Forest, Mono, White) in Settings —
  White is a neutral white-text theme made for dark appearance
- System / Light / Dark theme, remembered between launches
- **Player artwork shape**: Square, Round, Original, or Full screen (fills the top of the player edge-to-edge and blends into the background)
  on the player screen and mini player, in Settings → Appearance
- **Open-source licenses** page in Settings → About (MIT for this app,
  Apache 2.0 for the libraries it uses)
- Sort order and short-clip filter are remembered too

## Install the APK

Download the latest APK from the
[Releases page](https://github.com/chir-source/music-android--player/releases),
then:

1. Copy the APK to your phone.
2. Tap it and allow "Install unknown apps" for your file manager if Android asks.
3. Open Music and allow access to audio files (and notifications, so the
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
│   ├── ArtColor.kt          Cover-art colour extraction for backgrounds
│   └── Theme.kt             Material 3 / dynamic colour
└── util/Utils.kt            Duration/size formatting, .lrc parser
```

## Tech stack

Kotlin · Jetpack Compose (Material 3) · Media3 ExoPlayer + Session ·
SQLite · Coroutines/Flow

## Privacy

Music has **no internet permission** and collects nothing. Playlists,
favourites and play counts live in a local SQLite database on the phone.
The only permissions are reading audio files, showing the playback
notification, running the foreground playback service, and opening the
system equalizer. Android system backup / device transfer includes
the local database (playlists, favourites, play counts, positions)
and settings/session/widget preferences; song files and crash logs
are not included.

## Licence

Music is free and open-source software under the **MIT License**.
Copyright (c) 2026 Sathi Patra. See [LICENSE](LICENSE) for the full
text. The libraries it is built with (AndroidX, Media3, Kotlin,
kotlinx.coroutines and Guava) are used under the Apache License,
Version 2.0; their full licence text is in the app under
Settings → About → Open-source licenses.

### New in 2.0.32

- Safer tag editing for large MP3s: saving now streams in small
  chunks instead of loading the whole song into memory, so editing
  a long mix or audiobook no longer risks an out-of-memory crash,
  especially on phones with less RAM. A verified backup is kept
  while saving; if the app is killed mid-save, the original song
  is restored on the next launch and Music says so. Saving needs
  free space for about two copies of the song, and damaged or
  unusually large existing tags are refused with the file
  unchanged.
- Stricter MP3 checking before a tag edit: the first audio frames
  must be valid and agree with each other, so a mis-detected file
  is refused instead of rewritten around the wrong bytes.
- Less battery use: volume normalisation no longer forces fast
  polling while playing, and the position timer rests while
  paused.
- Long titles stay visible in Edit tags: Title, Artist and Album
  wrap over up to four lines instead of scrolling sideways out
  of sight.
- Full screen artwork: sliding the cover now shows the next /
  previous song's cover entering beside the current one, like
  the normal artwork shapes, instead of blank background until
  the song changed.

### New in 2.0.31

- Multi-disc albums play in the right order: Disc 1 finishes
  before Disc 2 starts, and song details show the disc number.
- Folders with the same name in different places (for example
  "Music" and "Download/Music", or the same folder on an SD
  card) are now separate folders, labelled so they can be told
  apart. Folders with a unique name are unchanged.
- Pressing play on a headset or Bluetooth device after the app
  was closed now resumes the saved queue at the saved position,
  with shuffle, repeat, speed and queue source restored.
- Continuous integration (GitHub Actions) runs the unit tests
  and a debug build on every push and pull request, with a
  lint report.

### New in 2.0.30

- Library scan failures are now visible with a Retry option;
  the previous library stays on screen and a failed scan is
  never treated as an empty library.
- Database work runs in the background instead of on the main
  thread, and playback-position saves refresh only positions.
- Backup restore validates the whole file first, applies
  database changes in one transaction, and only restores
  known settings with correct types and values — a damaged or
  crafted backup cannot corrupt data or crash the app.
- Files opened from a file manager no longer write play
  counts or resume positions; tag-edit overrides clear once
  the library catches up.

### New in 2.0.29

- Tag editor safety: editing title/artist/album no longer deletes
  embedded cover art; unsafe or unusual MP3 tags are refused with
  the file unchanged; failed writes try to restore the original.
  Cover picks must be PNG/JPEG. Tag-save errors are reported
  honestly instead of always saying "Tags saved".
- Double-tap seek time now shows in Full screen artwork.
- Queue: scroll to the top and keep pulling to close the queue
  smoothly back to the player (both phones).
- Reliability: external files opened from a file manager get
  stable distinct identities and no longer overwrite the saved
  library session; volume automation and position saving do far
  less background work; crossfade is a single-player fade-out /
  fade-in (tracks do not overlap).

### New in 2.0.28

- Fixed the crash on open (VerifyError from the crash log): the
  player screen had grown past the Android bytecode verifier's
  register limit. Artwork and controls now live in their own
  composables, and the crash-log screen from 2.0.27 stays.

### New in 2.0.27

- Diagnostic build for the crash on open: if Music crashes, the next launch shows a plain crash-log screen with **Send log** and **Copy log**, plus **Delete log and open Music** (which also clears saved UI state from older versions). Nothing is sent automatically.

### New in 2.0.26

- Urgent fix for 2.0.25 closing immediately on open: saved UI state now uses explicit keys, so an update can no longer restore a saved value into the wrong setting. All 2.0.25 changes are kept.

### New in 2.0.25

- Settings → Playback → **Volume slider on player**: turn the
  player volume slider off; a two-line song name then fits
  without the player screen scrolling.
- **Slide down anywhere** on the player to the mini player and
  **slide up anywhere** to open the queue, no extra button
  needed (Settings → Playback → Slide player up / down).
- **Delete from queue** in every queue song's ⋮ menu, including
  the playing song, with Undo. Only the queue entry is deleted;
  the song file stays on the phone.

### New in 2.0.9 (local test build)

- Android 12 and older (SDK 31 and below, including Poco M2 Pro):
  the native player now matches the Compose player — volume slider
  synced with hardware buttons, sleep timer, playback speed, A-B
  repeat, synced lyrics with tap-to-seek, add to playlist, edit
  tags, artwork shape / swipe / double-tap settings, neighbour
  covers while swiping, and a full queue (Playing from, Now
  playing card, Next up / Played earlier with artwork rows, move /
  play next / remove with Undo, save as playlist, shuffle next up,
  clear queue).

### New in 2.0.2

- Android 11 player: the separate player window never presented
  on Poco M2 Pro (even the 2.0.1 teal diagnostic stayed black),
  so the plain native player now lives inside the main window
  that demonstrably draws. No second window, no Compose player
  tree, same small memory. Android 12+ unchanged.

### New in 2.0.1

- Android 11 player: bright diagnostic first frame shown immediately, player built after it draws; removed software layers, disabled-preview and zero-transition flags that presented as a black window on Poco M2 Pro.

### New in 2.0.0

- Android 11 and older (including Poco M2 Pro): the full player is
  now a plain native Android screen with software rendering —
  no Compose, no hardware-acceleration surface, no animations or
  layers — after every Compose version of that screen painted
  black on that phone while its controls kept working. It has a
  solid background from the first frame, one small 384px cover,
  and the lightest memory use of any version. Play, seek, queue,
  lyrics, favourite, share and equalizer are all there. Android
  12 and newer keep the animated player unchanged.

### New in 1.9.9

- Android 11 and older (including Poco M2 Pro): the full player
  opens in its own separate window with a fresh surface on every
  tap, instead of inside the library window that painted black
  until the app was minimised/reopened. The library is not
  composed in that window at all.
- Smaller memory: player artwork is decoded at 512px instead of
  1024px, the artwork cache is 12 MB (8 MB on Android 11 and
  older, with lighter-weight cover bitmaps there), and neighbour
  covers are no longer prefetched on Android 11 and older.

### New in 1.9.8

- Android 11 and older (including Poco M2 Pro): the full player is
  now a standalone opaque screen. The library is not composed
  underneath it, and artwork pager clipping/translation, animated
  title/background, scrolling and edge-to-edge layers are removed,
  with a forced redraw on open. This fixes the black player that
  only appeared after minimising/reopening the app.

### New in 1.9.7

- Android 11 and older: tapping the mini player opens the full
  player immediately as a plain opaque screen, with no morph
  animation layer. This fixes a black screen on an Android 11
  phone that only cleared after lock/unlock. Pull down still
  minimises on release.

### New in 1.9.6

- Sort by menus: Songs (existing), Albums, Artists, Folders and
  Playlists (custom order, name, most songs, longest).
- Full player can no longer open invisibly: the sheet is opaque
  while travelling, settles with no transform/clipping layer, and a
  watchdog snaps it fully open if the morph animation stalls.

### New in 1.9.5

- Smooth Playlists grid reorder: neighbours glide with a no-bounce spring, dragged card settles on both axes, animated lift.
- Mini-player tap reliably opens the full player (tap and swipe-up share one gesture on the song area).
- "New playlist" button stays reachable with many playlists: add-to-playlist sheets scroll, button pinned.
- Background is now a dark, muted cover-colour gradient, darker toward the bottom, like YouTube Music.

### New in 1.9.4
- Resuming a paused song starts 20 seconds before where you paused
  (from the beginning if you paused in the first 20 seconds),
  including Next / Previous into a half-played song. Continue
  listening still shows the true paused position.
- Double-tap seek adds up in the display: three 10-second taps show
  +30s; a tap the other way nets off.
- Widget elapsed/total time uses hours for long songs (1:05:20).
- The player volume slider follows the phone volume buttons both
  ways.
- New Original artwork shape: the full player fits the whole cover
  at its own aspect ratio with no crop. Mini player and lists stay
  square so rows stay uniform.

### New in 1.9.3
- Widgets fit narrower launchers: each placed widget now picks a
  layout variant from the size its launcher reports. On a narrow
  grid the large widget hides shuffle/repeat (and the heart when
  very narrow) instead of clipping them at the edges, and the
  compact widget hides the heart so previous/play/next are never
  squeezed or obscured. Wide widgets keep every control. If an
  already-placed widget still looks clipped after updating, remove
  and re-add it once so the launcher picks up the new layout.

### New in 1.9.2
- Most played no longer stays empty while Recently played fills:
  songs played under older builds (last-played time recorded,
  play count left at 0) are backfilled to at least one play, Most
  played counts them, and repeat-one / replaying the same song
  counts each play.

### New in 1.9.1
- Widget colour no longer reverts to the previous song: only the
  playback service writes widget colours, keyed by song/theme.
- Tag editor changes appear everywhere immediately (library, queue,
  player, mini player, notification, widget), no manual refresh.
- Playlist/backup import use the strongest system-picker MIME
  filter; some providers may still display unsupported files
  greyed out, which Android does not let apps hide.

### New in 1.9.0
- Paused play icon no longer flashes the pause icon on song change;
  playlist import picker shows only .m3u/.m3u8 playlist files;
  widgets update their theme from the playback service on every
  song change (even with the app closed) and use a colourful
  semi-transparent background matching the song/theme.
- Gapless playback, optional volume normalisation (ReplayGain tags,
  otherwise an approximate loudness estimate), lyrics search from
  .lrc files, pin playlists to the top, Recently added smart
  playlist (7/30 days), one-file backup/restore of playlists,
  favourites, history and settings, tag editor (MP3 writes tags and
  cover into the file; other formats update library fields), sleep
  timer end-of-song/end-of-queue with fade, A-B repeat, and optional
  headphone/Bluetooth auto-resume/pause (off by default).
- Settings are organised into Appearance / Playback / Library /
  Backup / About cards with settings search.
