# Development handoff

This file records the current implementation so future work can continue without relying on chat history.

## Current app

- Android app in `android-app/`, package `com.opiekacztoster.navidrome`.
- Kotlin, Jetpack Compose, Material 3, AndroidX lifecycle, and Media3.
- `MainActivity.kt` contains the connection screen, album grid, search, album/track views, mini-player, and playback settings.
- `NavidromeApi.kt` uses Navidrome's Subsonic-compatible API v1.16.1: API-key authentication, newest albums, playlists and their tracks, song search, streams, downloads, and cover art.
- `CredentialsStore.kt` encrypts the API key with AES/GCM and Android Keystore.
- `OfflineMusicStore.kt` downloads audio into app-private storage and stores track metadata in SQLite. Downloaded tracks remain available after disconnecting and take precedence over server streams during playback.
- `MusicPlaybackService.kt` hosts background playback using a MediaSession and two ExoPlayers for equal-power crossfades.
- `AdaptiveTransitionPlanner.kt` uses track BPM to select a transition duration; missing or invalid BPM uses a 4.5-second base duration.
- Playback settings can disable adaptive transitions or scale their duration from 0.5x to 1.5x. Values are stored in `PlaybackPreferences.kt`.
- The library provides album, playlist, and `Offline / Pobrane` views. Tracks can be downloaded or removed individually; album and playlist views provide bulk download actions.

## Build and tests

- `compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`.
- Verified with Gradle 8.13 and JDK 17.0.2.
- Build: `gradle -p android-app :app:assembleDebug`
- Unit tests: `gradle -p android-app :app:testDebugUnitTest`
- Last verified: `:app:testDebugUnitTest` and `:app:assembleDebug` passed; all 3 planner tests passed.
- Debug APK output: `app/build/outputs/apk/debug/app-debug.apk` (relative to `android-app`).
- `gradle/wrapper/gradle-wrapper.properties` exists, but the Gradle wrapper launcher and wrapper JAR are not currently present. Builds so far used a locally installed Gradle 8.13.

## Known limitations

- Search currently returns songs only; browsing starts with the newest albums.
- Adaptive mixing uses BPM metadata, not waveform analysis, musical-key matching, or beat-phase alignment.
- The UI is an initial Spotify-inspired dark layout; detailed personal styling and other playback preferences are not implemented yet.
- Playlist editing, artist browsing, and release APK/signing workflow are not implemented.

## Suggested continuation

In a new conversation, open this same repository/worktree and ask the agent to read `android-app/DEVELOPMENT.md` first. Then choose one feature to tackle and describe the desired behavior or provide a screenshot/reference for the UX.
