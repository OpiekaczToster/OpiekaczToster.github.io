# Development handoff

This file records the current implementation so future work can continue without relying on chat history.

## Current app

- Android app in `android-app/`, package `com.opiekacztoster.navidrome`.
- Kotlin, Jetpack Compose, Material 3, AndroidX lifecycle, and Media3.
- `MainActivity.kt` contains the connection screen, album grid, search, album/track views, mini-player, and playback settings.
- `NavidromeApi.kt` uses Navidrome's Subsonic-compatible API v1.16.1: API-key authentication, newest albums, album tracks, song search, streams, and cover art.
- `CredentialsStore.kt` encrypts the API key with AES/GCM and Android Keystore.
- `MusicPlaybackService.kt` hosts background playback using a MediaSession and two ExoPlayers for equal-power crossfades.
- `AdaptiveTransitionPlanner.kt` uses track BPM to select a transition duration; missing or invalid BPM uses a 4.5-second base duration.
- Playback settings can disable adaptive transitions or scale their duration from 0.5x to 1.5x. Values are stored in `PlaybackPreferences.kt`.

## Build and tests

- `compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`.
- Verified with Gradle 8.13 and JDK 17.0.2.
- Build: `gradle -p android-app :app:assembleDebug`
- Unit tests: `gradle -p android-app :app:testDebugUnitTest`
- Last verified: both commands passed; all 3 planner tests passed.
- Debug APK output: `app/build/outputs/apk/debug/app-debug.apk` (relative to `android-app`).
- `gradle/wrapper/gradle-wrapper.properties` exists, but the Gradle wrapper launcher and wrapper JAR are not currently present. Builds so far used a locally installed Gradle 8.13.

## Known limitations

- Search currently returns songs only; browsing starts with the newest albums.
- Adaptive mixing uses BPM metadata, not waveform analysis, musical-key matching, or beat-phase alignment.
- The UI is an initial Spotify-inspired dark layout; detailed personal styling and other playback preferences are not implemented yet.
- No offline library cache, playlist editing, artist browsing, or release APK/signing workflow yet.

## Proposed feature roadmap

Implement these as separate increments in the order below. Accessibility is a requirement for every UI change, not a final standalone phase.

1. **Home screen and navigation**
   - Add bottom navigation for Library, Search, and Settings.
   - Make the Library landing screen show recently added albums and shortcuts to library sections.
   - Give album details their own screen and preserve the previous screen's context when navigating back.
   - Keep the mini-player above the navigation bar and open a full player when it is tapped.
   - Adapt the album grid to available screen width.
2. **Full player and persistent queue**
   - Add a full player with artwork, track metadata, progress, and playback controls.
   - Show the queue and allow playing a track next, removing tracks, and reordering them.
   - Restore the queue, current track, and playback position after the app is restarted.
   - Add shuffle and repeat controls; split these into a follow-up increment if needed.
3. **Library browsing**
   - Add dedicated album and artist views, including artist details with albums and tracks.
   - Add sorting and support for larger libraries.
   - Add genre browsing if the server provides the necessary metadata.
4. **Search across the library**
   - Search songs, albums, and artists, grouping results by type.
   - Let users open the relevant details or start playback from results.
   - Provide clear loading, empty-result, and error states.
5. **Favorites**
   - Let users mark tracks as favorites and browse a dedicated favorites view.
   - Synchronize favorites with Navidrome where supported.
6. **Playlists**
   - Browse playlists and support creating, renaming, and deleting them.
   - Add and remove tracks and change their order.
   - Verify API and account support for editing before implementation.
7. **Offline listening**
   - Download selected tracks or albums, show progress, allow cancellation and removal, and manage storage.
   - Define how downloaded content responds to changes in the server library.
8. **Playback extras**
   - Add a sleep timer.
   - Consider lyrics after choosing a source, then evaluate further transition settings.

For each UI increment, verify TalkBack labels and focus order, touch target size, contrast, text scaling, and understandable loading, empty, and error states.
