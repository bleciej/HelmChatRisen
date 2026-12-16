# Google Play release procedure — HelmChat Risen

Checklist prepared on 2026-11-29 and updated for the V1.9 release metadata on
2027-01-03, based on the current repository state and official Play Console
documentation (links at the end). It applies to publishing **this app**, not to a
generic release recipe.

## 0. Starting state — verify before you begin

| Item                  | Value in the repository                                                                                                                                                                                  |
|-----------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Application ID        | `dev.communicator.helmchatrisen` (immutable; Play does not allow changing it later)                                                                                                                      |
| Version in source     | `appVersionName = "1.9"`, `appVersionCode = 9`, tag `V1.9`, date `2027-01-03` in [`app/build.gradle.kts`](../app/build.gradle.kts)                                                                       |
| Version note          | The source metadata is already bumped to 1.9/9. Before publishing, confirm the release includes only intended changes and that the final tag/commit matches what you upload.                             |
| SDK                   | `minSdk 26`, `targetSdk 37`, `compileSdk 37.2` — meets the Play requirement (from 2026-08-31: target ≥ API 36).                                                                                          |
| Artifact for Play     | One signed `.aab` from `bundleRelease`. The three APKs (per-ABI + universal) are for F-Droid/sideloading.                                                                                                |
| `versionCode` on Play | `9` for this source version (must be higher than the last uploaded Play build) — **not** `900` from the F-Droid recipe.                                                                                  |
| Signing               | Four Gradle properties (`releaseStoreFile`, `releaseStorePassword`, `releaseKeyAlias`, `releaseKeyPassword`) provided outside the repo. Without them the build "succeeds", but the artifact is unsigned. |

## 1. Up-front decisions in Play Console

1. **Account type.** For personal accounts created **after 2023-11-13**,
   production is blocked until a closed test is completed: at least **12 testers
   opted in continuously for 14 days**, then an application for production access
   (review usually ≤ 7 days). Older accounts/organizations do not have this
   requirement, but testing is still recommended.
2. **New app or update.** If this is an update, `versionCode` must be higher than
   the last one uploaded, and the app signing key certificate must match the one
   in Console. The existing app's state cannot be read from the repo — check it
   in Console before building.
3. **Play App Signing.** New apps are automatically enrolled: Google holds the
   *app signing key*, you hold the *upload key* (RSA ≥ 2048 bit) and use it to
   sign the AAB. A local self-signed `keystore.jks` used for sideload/F-Droid
   builds does **not** automatically become the upload key. If you want the same
   key as F-Droid and sideload, upload its copy as the *app signing key* during
   setup; keep in mind that final user APKs are still signed by Google.
   `keystore.jks` is in `.gitignore` and is not tracked — do not change that.
4. **Privacy policy — blocker.** Google requires a public URL in the store
   listing **and** a link in the app. The repository currently contains neither
   the content nor the link. Add them before submitting for review. The content
   should describe: microphone access and speech transmission to the
   rider-selected Jitsi server, support for custom HTTP servers, local storage of
   JWT and recent rooms, no ads, and no analytics in release dependencies.
5. **Permissions and policies.** Prepare justification for `RECORD_AUDIO`,
   `BLUETOOTH_CONNECT`, `POST_NOTIFICATIONS`, a foreground service of type
   `microphone`, and `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (the last one is
   often rejected if it is not essential to the feature). The permissions form
   may require a demo video. `android:usesCleartextTraffic="true"` (custom HTTP
   servers) also requires a ready explanation.

## 2. Prepare the source tree

1. Decide the release number and synchronize all locations:

   - [`app/build.gradle.kts`](../app/build.gradle.kts): `appVersionName`,
     `appVersionCode`, `appReleaseDate` (the `V$appVersionName` tag is derived
     automatically).
   - [`RELEASE_NOTES.md`](../RELEASE_NOTES.md): heading, release matrix, new chapter
     with date and verification section, installation notes.
   - [`README.md`](../README.md): output file names in "Building".
   - [`fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`](../fastlane/metadata/android/en-US/changelogs/9.txt):
     short change description (source for the "What's new" field, 500-character
     limit).
   - Only for a parallel F-Droid release: the recipe in [`fdroid/`](../fdroid/) (see
     [`docs/FDROID_RELEASE.md`](FDROID_RELEASE.md) for notes; commit pin,
     `versionCode = 900`, `arm64-v8a` selection for V1.9). Do not use that
     code on Play.

2. Check that `versionCode` is higher than on Play, commit the changes, and build
   from a clean tag:

   ```bash
   git status --short
   git log --oneline V1.9..HEAD        # check what will go into the release (adjust base tag)
   git add -A && git commit -m "release: X.Y"
   git tag -a VX.Y -m "HelmChat Risen X.Y"
   git push && git push origin VX.Y
   git checkout tags/VX.Y
   ```

   Do not publish artifacts from a dirty tree or from a commit whose metadata
   does not match the intended release version/tag.

## 3. Build environment

- JDK 21 for the Gradle daemon (the app source remains Java 11), Android SDK 37.2.
- Jitsi 13.4.0 is built from source and taken from `mavenLocal()` —
  [`settings.gradle.kts`](../settings.gradle.kts) has no remote Jitsi repository.
  Without a locally published SDK the build is not reproducible:

  ```bash
  export PATH="$PWD/build/helmchat-jitsi-build/node24/bin:$PATH"
  export GRADLE_OPTS="-Dorg.gradle.java.installations.paths=$PWD/build/helmchat-jitsi-build/jdk17 -Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8"
  ./scripts/build-jitsi-libre-sdk.sh
  ./gradlew :app:dependencies --configuration releaseRuntimeClasspath
  ```

  The last command should confirm there are no Play Services, Firebase, GMS,
  analytics, install-referrer, or Google Sign-In dependencies.

- Signing (use the **upload key**, not the F-Droid key) in
  `~/.gradle/gradle.properties`:

  ```properties
  releaseStoreFile=/absolute/path/upload-keystore.jks
  releaseStorePassword=...
  releaseKeyAlias=upload
  releaseKeyPassword=...
  ```

## 4. Quality gates before upload

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug --console=plain \
  --no-daemon --max-workers=2 \
  -Dorg.gradle.jvmargs="-Xmx4096m -Dfile.encoding=UTF-8"
./gradlew connectedAndroidTest        # requires an emulator/device
```

Manual smoke test (record results in `RELEASE_NOTES.md`):

- [ ] app launch (no `Theme.AppCompat` / React Native crashes),
- [ ] joining an audio-only room on the selected server, participant count,
- [ ] mute/unmute from the screen and from the notification, ending the call and returning to the home screen,
- [ ] PiP and foreground-service notification,
- [ ] call timer and its continuity after reconnect,
- [ ] intercom/speaker switching on a **physical phone with a helmet** (confirm on real hardware before a broad rollout),
- [ ] background radio behavior (ducking instead of pausing), network loss and rejoin,
- [ ] permission dialog, language selection, battery-optimization exemption prompts.

## 5. Build the artifact for Play

```bash
./gradlew clean bundleRelease --console=plain
jarsigner -verify -verbose -certs \
  app/build/outputs/bundle/release/HelmChatRisen-<version>-release.aab
```

- Run `bundleRelease` **separately** from `assembleRelease`: the `isBundleBuild`
  flag disables ABI splits only for `bundle*` tasks, so the AAB has a single
  universal output.
- Optionally confirm the manifest:
  `bundletool dump manifest --bundle=<aab> --xpath=/manifest/@versionCode`.
- Archive the `app/build/outputs/mapping/release/mapping.txt` file together with
  the AAB (R8 mapping is needed to read crashes from Android vitals) and the
  certificate fingerprint.
- **Do not upload** `HelmChatRisen-*-release-*.apk` or the F-Droid package
  `dev.communicator.helmchatrisen_800.apk` to Play.

## 6. Configure the listing in Play Console

**Store presence → Store listing**

- Title ≤ 30 characters (`HelmChat Risen`), short description ≤ 80, full ≤ 4000 —
  texts can be adapted from
  [`fastlane/metadata/android/en-US/`](../fastlane/metadata/android/en-US/).
- "What's new" ≤ 500 characters from the new `changelogs/<versionCode>.txt` file.
- 2–8 phone screenshots (4 are in `fastlane/.../phoneScreenshots/`), 512×512 icon,
  1024×500 feature graphic; category *Communication*.
- Language versions: at least `pl-PL` and `en-US`; the app already has 29 other
  locales, but the store description must be translated separately.

**Monitor and improve → Policy and programs → App content**

- [ ] privacy policy (URL + link in the app — see section 1.4),
- [ ] ads: **No**,
- [ ] target audience: not children; content rating questionnaire completed,
- [ ] Data safety: speech sent to the Jitsi server selected by the user, no data
      collected by the developer, JWT and recent rooms stored locally, no
      ads/analytics; also describe behavior with HTTP servers,
- [ ] Permissions declaration, if Console shows it (together with a video and
      justification for the permissions from section 1.5),
- [ ] Sign-in details: "All functionality is available without special access"
      (JWT is an optional field, not a user account),
- [ ] reviewer notes: how to test without an account (e.g. the `meet.ffmuc.net`
      preset), that `meet.jit.si` has moderator limitations, and that helmet
      audio requires hardware.

**Protected with Play → Play app signing**

- Confirm the upload key certificate and (for an existing app) the signing key
  match. Changing the signing key after publication is impossible without a key
  upgrade.

## 7. Release

1. Upload the AAB to **internal testing**, install the Play-signed version, and
   repeat the smoke test. Check the pre-launch report.
2. Promote to **closed testing** and invite testers (minimum 12, continuously for
   14 days for new personal accounts). Collect feedback and fixes.
3. After meeting the requirements, submit an **Apply for production** request in
   Dashboard; answer the questions about testing, the app, and production
   readiness.
4. In production, use a staged rollout (e.g. 10% → 50% → 100% at 24 h intervals).
   Monitor Android vitals (crash/ANR), reviews, and halt the rollout if there is
   a regression.
5. After full rollout: publish the GitHub release for tag `VX.Y`, finalize the
   date in `RELEASE_NOTES.md`, archive the AAB + `mapping.txt` + fingerprint. The
   next version **must** have a higher `versionCode`.

## 8. Project-specific pitfalls

| Risk                                                               | Action                                                                                                               |
|--------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------|
| AAB built together with `assembleRelease`                          | Run `bundleRelease` as a separate command (`isBundleBuild`).                                                         |
| Missing signing properties                                         | The build will "pass", but the AAB will be unsigned — `jarsigner -verify` must pass.                                 |
| Stale/contradictory metadata on a release branch                   | Verify `app/build.gradle.kts`, notes, README, and changelog match the intended version, then build from a clean tag. |
| `versionCode 900` from F-Droid                                     | Use the Gradle code on Play (`9` for V1.9); `900` is only in the F-Droid recipe (ABI-specific `100 * versionCode`). |
| Local FLOSS Jitsi in `mavenLocal()`                                | Run `scripts/build-jitsi-libre-sdk.sh` first; otherwise the dependency will not resolve.                             |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` and cleartext HTTP          | Have justification ready; if rejected, remove the prompt/limit HTTP instead of fighting review.                      |
| Missing privacy policy                                             | Add it before the first submission (also required in the app).                                                       |
| Helmet audio and real reconnect not confirmed on physical hardware | Plan a test on a phone with an intercom before a broad rollout.                                                      |

## 9. Official sources

- [Create and set up your app](https://support.google.com/googleplay/android-developer/answer/9859152)
- [Target API level requirements for Google Play apps](https://support.google.com/googleplay/android-developer/answer/11926878)
- [Use Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756)
- [App testing requirements for new personal developer accounts](https://support.google.com/googleplay/android-developer/answer/14151465)
- [Declare permissions for your app](https://support.google.com/googleplay/android-developer/answer/9214102)
- [Prepare your app for review](https://support.google.com/googleplay/android-developer/answer/9859455)
- [Version codes](https://support.google.com/googleplay/android-developer/answer/17367361)
