# Contributing to HelmChat Risen

Thanks for your interest in improving HelmChat Risen. This project is an
audio-only, motorcycle-optimized voice intercom for Android built on the Jitsi
Meet SDK. Contributions should preserve that focus: reliable voice communication,
glove-friendly controls, and conservative bandwidth/battery use.

## Before you start

- Read the [README](../README.md) for the project overview and build layout.
- Follow the [Code of Conduct](CODE_OF_CONDUCT.md).
- For security vulnerabilities, **do not** open a public issue. Use the
  [Security Policy](SECURITY.md).
- For larger changes, open an issue first so the approach can be discussed before
  implementation.

## Development setup

### Requirements

- JDK 21 for the Gradle daemon (app source stays Java 11 compatible)
- Android SDK platform 37.2 and Android build tools
- Node.js 24 or newer for the Jitsi SDK source build
- An Android device or emulator for UI/connection verification (not required for
  unit tests and lint)

### First build

The app consumes a FLOSS-only Jitsi SDK from `mavenLocal()`. Before the first
build (and after cleaning `~/.m2/repository`), publish it from source:

```bash
export PATH="$PWD/build/helmchat-jitsi-build/node24/bin:$PATH"
export GRADLE_OPTS="-Dorg.gradle.java.installations.paths=$PWD/build/helmchat-jitsi-build/jdk17 -Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8"
./scripts/build-jitsi-libre-sdk.sh
```

Then build and verify:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
```

For instrumented tests (device/emulator required):

```bash
./gradlew connectedAndroidTest
```

## What makes a good change

- Keep changes small and focused. Avoid unrelated refactors.
- Preserve the motorcycle-optimized UX: high contrast, extra-large touch targets,
  glove-friendly controls, and audio-only behavior.
- Keep video disabled and bandwidth conservative. Any Jitsi configuration change
  must remain audio-only.
- Keep user-facing strings in `app/src/main/res/values/strings.xml` (English is
  the default catalog) and update translations in `values-*`. Keep placeholders
  identical for every translated key.
- Do not commit secrets, keystores, local SDK paths, or generated build outputs.
  Release signing properties are supplied out of band.
- Be careful with manifest permissions and foreground service declarations;
  explain any additions in the pull request.
- Do not add non-FLOSS dependencies or change the Jitsi integration in ways that
  break the F-Droid build path.

## Tests and verification

- Add or update unit tests when behavior changes.
- Update Compose previews when UI changes.
- Run the relevant checks before opening a PR:

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

If you cannot run a device/emulator check, say so clearly in the PR and list the
manual verification steps.

## Pull requests

1. Fork the repository and create a branch from `master`.
2. Make your changes with clear commit messages.
3. Make sure build/tests/lint pass locally.
4. Open a pull request using the PR template.
5. Include screenshots or a short recording for UI changes.
6. Link the related issue when there is one.

## Reporting bugs and requesting features

- Use the [bug report template](https://github.com/bleciej/HelmChatRisen/issues/new?template=bug_report.yml)
  for defects.
- Use the [feature request template](https://github.com/bleciej/HelmChatRisen/issues/new?template=feature_request.yml)
  for enhancements.
- Include device model, Android version, app version, Jitsi server, and
  reproduction steps when reporting call/connectivity problems.

## License

By contributing, you agree that your contributions will be licensed under the
[MIT License](../LICENSE).
