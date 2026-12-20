# HelmChat — Risen

**Voice intercom for motorcyclists.** An Android, audio-only push-and-talk-style group calling app built on the Jitsi Meet SDK, with an interface designed to be operated with gloves on — at speed.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="30%" alt="HelmChat screenshot 1" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="30%" alt="HelmChat screenshot 3" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="30%" alt="HelmChat screenshot 4" />
</p>

## Why HelmChat?

Riders need reliable voice communication, not video. HelmChat strips everything a motorcyclist doesn't need out of a standard Jitsi client:

- **Audio-only conferences** — video streams are strictly disabled (`startAudioOnly`, `startWithVideoMuted`, `startLastN=0`, `channelLastN=0`) and the Opus codec is capped at 24 kbps to keep data usage and battery drain minimal.
- **Glove-friendly controls** — a 168 dp mic toggle, 84 dp leave button and 76 dp drop-downs with haptic feedback; everything is reachable while wearing gloves.
- **High-contrast dark theme** — readable in direct sunlight and at night.
- **Helmet intercom routing** — Bluetooth SCO/HFP audio routing via `AudioManager` with a dedicated helmet/speaker toggle for A2DP and HFP headsets.
- **Motorcycle-tuned reconnection** — the bundled Jitsi JS is patched at build time to shorten the conference reload countdown to ~5 s; Jitsi's own XMPP/backoff recovery is intentionally left untouched. Native reconnect deadlines and offline pausing keep a transient network drop from feeling like a dropped call.
- **Foreground service** — an ongoing notification (with mute and end actions) keeps the call alive while the app is in the background; a one-time battery-optimization exemption is requested so Android doesn't kill the connection on the road.

## Features

- Join or create an audio room on any Jitsi server.
- Curated drop-down of public Jitsi servers (meet.ffmuc.net, freejitsi01.netcup.net, webex.muc.ccc.de, meet.systemli.org, meet.in-berlin.de, meet.opensuse.org), plus support for custom self-hosted instances. Servers can be added to or removed from the list; the curated entries stay the defaults and the rider's changes persist across restarts. `meet.jit.si` is not curated because it requires a signed-in host to start a room, but it still works when entered as a custom server.
- Optional **JWT token** field for token-authenticated Jitsi deployments.
- **Recent rooms** — the last 8 rooms persist across restarts and can be re-joined with one tap, edited or deleted.
- **Invite friends** — share a room invitation (room name + plain browser link) from the join screen or from an active call; recipients without the app can join in a browser.
- **Host sign-in aware** — reads the server's own `config.js` and, when it requires a signed-in moderator, offers an **“I am the host”** action (on the join screen and while waiting in the room's lobby) that opens the room in the system browser (never in the native Jitsi app, even when it is installed), so the host can sign in, start the meeting and let the app join it as a participant.
- **Background media controls** — when background music/radio is playing, the call screen shows large previous/play-pause/next buttons so the rider can control playback without leaving the intercom.
- **30 languages** with an in-app picker (flags, alphabetical, persists across restarts) and full Android 13+ per-app language integration.
- **Adaptive layout** — one pane on phones, list-detail side-by-side on tablets and foldables (Compose Material 3 Adaptive + Navigation 3).

## Tech stack

| Component     | Choice                                                                          |
|---------------|---------------------------------------------------------------------------------|
| Language      | Kotlin, Java 11 compatibility                                                   |
| UI            | Jetpack Compose, Material 3, Compose Material Adaptive                          |
| Navigation    | Jetpack Navigation 3 (`rememberNavBackStack` + `NavDisplay`)                    |
| Async / state | Kotlin Coroutines, `StateFlow`                                                  |
| VoIP          | Jitsi Meet SDK 13.4.0, built locally from source with `LIBRE_BUILD=true`        |
| Audio routing | Android `AudioManager`, Bluetooth SCO/HFP                                       |
| Persistence   | DataStore Preferences (recent rooms), SharedPreferences (language < Android 13) |
| Build         | Gradle 9.6.0 (Kotlin DSL), AGP 9.5.3, version catalog                           |
| SDK levels    | compileSdk 37.2 / targetSdk 37 / minSdk 26                                      |

## Project layout

```
app/src/main/java/dev/communicator/helmchatrisen/
├── MainActivity.kt          # FragmentActivity hosting the Compose UI + Jitsi lifecycle
├── jitsi/                   # JitsiCallManager, JitsiServers, RoomLinks, ServerUrlNormalizer
├── audio/                   # BluetoothAudioRouter (SCO/HFP helmet routing)
├── service/                 # AudioCallService (microphone foreground service + notification)
├── ui/
│   ├── home/                # HomeScreen + HomeViewModel (join form, servers, recents)
│   ├── call/                # CallScreen + JitsiConferenceView (embedded JitsiMeetView)
│   ├── navigation/          # Navigation 3 routes
│   └── theme/               # High-contrast motorcycle theme
└── data/                    # RecentRoomsRepository, AppLanguage
```

## Building

Requirements: JDK 21 for the Gradle daemon (app source stays Java 11 compatible), Android SDK platform 37.2 and Android build tools.

The app consumes a **FLOSS-only Jitsi SDK** from `mavenLocal()`. Before the first
build (and after cleaning `~/.m2/repository`), publish it from source with Node.js
24 or newer. The generated toolchain and checkout are kept inside the gitignored
project `build/` directory (`build/helmchat-jitsi-build/` and
`build/helmchat-jitsi-sdk/`), not in `~/.cache`:

```bash
export PATH="$PWD/build/helmchat-jitsi-build/node24/bin:$PATH"
export GRADLE_OPTS="-Dorg.gradle.java.installations.paths=$PWD/build/helmchat-jitsi-build/jdk17 -Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8"
./scripts/build-jitsi-libre-sdk.sh
```

The script pins `mobile-sdk-13.4.0`, sets `LIBRE_BUILD=true`, removes the
install-attribution dependency from `react-native-device-info` and refuses to
finish if any non-FLOSS POM metadata is published. Built AARs are never committed.

```bash
# Debug APK
./gradlew assembleDebug

# Unit tests (JVM)
./gradlew testDebugUnitTest

# Lint
./gradlew lintDebug

# Release APKs (arm64-v8a + armeabi-v7a + universal)
./gradlew assembleRelease

# Release App Bundle (run separately from assembleRelease)
./gradlew bundleRelease
```

Release APKs are **per-ABI** (`arm64-v8a`, `armeabi-v7a`) plus a universal build, and are R8-minified. ABI splits are disabled automatically for `bundle*`, so `bundleRelease` produces one AAB-compatible output. Outputs are written to `app/build/outputs/apk/release/` and `app/build/outputs/bundle/release/`:

- `HelmChatRisen-1.9-release-arm64-v8a.apk`
- `HelmChatRisen-1.9-release-armeabi-v7a.apk`
- `HelmChatRisen-1.9-release.apk` (universal)
- `HelmChatRisen-1.9-release.aab`

Release APKs keep Jitsi's WebRTC/React Native `.so` files compressed via `packaging.jniLibs.useLegacyPackaging = true` in [`app/build.gradle.kts`](app/build.gradle.kts), matching upstream Jitsi Meet. The source-built audio-only Jitsi SDK also drops the unused `react-native-video`/`react-native-youtube-iframe` playback backends and bundles only the ten Jitsi notification sounds that the intercom can still play; the unused WAV variants and MP3s for chat, lobby, reactions, recording/live streaming and E2EE are not packaged. Per-ABI downloads are about 21 MB (arm64-v8a, 22,391,488 B) and 19 MB (armeabi-v7a, 20,248,932 B), down from ~41 MB and ~32 MB with uncompressed libraries. The universal APK is 52,856,385 B. Installation takes longer and uses more app data because Android extracts the libraries at install time.

Release signing is supplied out-of-band via all four Gradle properties (`releaseStoreFile`, `releaseStorePassword`, `releaseKeyAlias`, `releaseKeyPassword`) and is never committed. **If they are absent the build still succeeds but produces unsigned, unverifiable artifacts.** Verify signed APKs before publishing, for example:

```bash
apksigner verify --print-certs app/build/outputs/apk/release/HelmChatRisen-1.9-release-arm64-v8a.apk
```

The build patches the merged Jitsi JS bundle (see the `androidComponents` block in [`app/build.gradle.kts`](app/build.gradle.kts)) to shorten the conference reload countdown to ~5 s; the patch fails loudly if the SDK bundle changes so the target can be updated deliberately.

## Installing and upgrading

Full history and upgrade notes are in [`RELEASE_NOTES.md`](RELEASE_NOTES.md#installation--upgrade-notes). In short:

- **1.8 → 1.9:** same application ID (`dev.communicator.helmchatrisen`), normal in-place upgrade.
- **1.7 → 1.8:** same application ID (`dev.communicator.helmchatrisen`), normal in-place upgrade with a smaller audio-only source-built SDK.
- **1.6 → 1.7:** same application ID (`dev.communicator.helmchatrisen`), normal in-place upgrade to the source-built FLOSS Jitsi SDK.
- **1.5 → 1.6:** same application ID (`dev.communicator.helmchatrisen`), normal in-place upgrade.
- **1.4 → 1.5:** application ID changed from `com.example.helmChatRisen` to `dev.communicator.helmchatrisen`; installs as a separate app and does not migrate recent rooms, JWT tokens or the language choice.
- Launcher label: `HelmChat Risen`. In-app title: `HelmChat - Risen`.
- Build and tag the final release commit before publishing; release artifacts require the signing properties described above.

## F-Droid

A candidate `fdroiddata` recipe, upstream app descriptions and build notes are in
[`fdroid/`](fdroid/) and [`docs/FDROID_RELEASE.md`](docs/FDROID_RELEASE.md).
Fastlane metadata is in [`fastlane/metadata/android/`](fastlane/metadata/android/).
The recipe builds the Jitsi SDK from source with `LIBRE_BUILD=true` before
assembling the per-ABI release APK; the linked doc lists the remaining steps
before an official inclusion request.

## Google Play

The release procedure for the Play Store — versioning, Play App Signing, AAB
packaging, policy declarations, testing tracks and staged rollout — is in
[`docs/GOOGLE_PLAY_RELEASE.md`](docs/GOOGLE_PLAY_RELEASE.md). Play uses the signed app
bundle; the per-ABI APKs remain for F-Droid and sideloading.

## Permissions

| Permission                                                               | Purpose                                     |
|--------------------------------------------------------------------------|---------------------------------------------|
| `RECORD_AUDIO`                                                           | Voice transmission                          |
| `BLUETOOTH`, `BLUETOOTH_ADMIN`, `BLUETOOTH_CONNECT`                      | Helmet/headset audio routing                |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MICROPHONE`                   | Keep the call alive in the background       |
| `POST_NOTIFICATIONS`                                                     | Ongoing call notification                   |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`                                   | Prevent Android from killing the connection |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `MODIFY_AUDIO_SETTINGS` | Core connectivity and audio                 |

## Testing

Unit tests (`app/src/test`) cover server URL normalization, preset matching, recent-room merging, JWT handling, room-link encoding, the language catalog ordering and the join-form view model. Run them with `./gradlew testDebugUnitTest`.

## Notes for contributors

See [CONTRIBUTING.md](.github/CONTRIBUTING.md) for the full contribution workflow, build checks, and pull request expectations. For security issues, see [SECURITY.md](.github/SECURITY.md).

- UI strings live in `app/src/main/res/values/strings.xml` (English is the default catalog) with translations in `values-*`; keep placeholders identical for every translated key. `app_name` and the documented `app_info_*` / `call_ending` fallbacks are intentionally non-translatable or English-only in some catalogs.
- Keep the motorcycle-optimized UX intact: high contrast, extra-large touch targets, glove-friendly controls, audio-only behavior.
- Keep video disabled and bandwidth conservative — any Jitsi configuration change must stay audio-only.

## License

This project is licensed under the [MIT License](LICENSE).
