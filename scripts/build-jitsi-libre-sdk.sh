#!/usr/bin/env bash
# Builds the pinned Jitsi Meet SDK from source with LIBRE_BUILD=true and publishes
# every generated Maven artifact to the local repository used by this project.
#
# The built AARs are intentionally NOT committed: F-Droid builds them from source
# in its recipe, and local builds must use the same reproducible input.
#
# Local toolchain: build/helmchat-jitsi-build/node24 and .../jdk17.
# Source checkout: build/helmchat-jitsi-sdk (both gitignored via /build).
set -euo pipefail

readonly PROJECT_ROOT="$(cd -P "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
readonly JITSI_REPO="https://github.com/jitsi/jitsi-meet.git"
readonly JITSI_TAG="mobile-sdk-13.1.1"
# Pin the tag to an immutable commit so F-Droid and local builds use identical inputs.
readonly JITSI_TAG_COMMIT="1a308a6873098c038cf264f3d8f5378bb975601b"
readonly SDK_VERSION="13.1.1"
# Keep the checkout on disk: node_modules alone is several GiB and /tmp is often tmpfs.
readonly WORK_DIR="${JITSI_SOURCE_DIR:-$PROJECT_ROOT/build/helmchat-jitsi-sdk}"
readonly LOCAL_MAVEN_REPO="${LOCAL_MAVEN_REPO:-$HOME/.m2/repository}"

if [[ -z "${ANDROID_HOME:-}" && -f "$PROJECT_ROOT/local.properties" ]]; then
  local_sdk_dir="$(grep -m1 '^sdk.dir=' "$PROJECT_ROOT/local.properties" | cut -d= -f2- || true)"
  if [[ -n "$local_sdk_dir" ]]; then
    export ANDROID_HOME="$local_sdk_dir"
    export ANDROID_SDK_ROOT="$local_sdk_dir"
  fi
fi

if ! node -e 'process.exit(Number(process.versions.node.split(".")[0]) >= 24 ? 0 : 1)' 2>/dev/null; then
  echo "Node.js 24 or newer is required to install Jitsi $JITSI_TAG dependencies." >&2
  echo "Set PATH so that 'node' and 'npm' point to the Node 24 installation." >&2
  exit 1
fi

if [[ ! -d "$WORK_DIR/.git" ]]; then
  echo "Cloning $JITSI_TAG into $WORK_DIR"
  git clone --depth 1 --branch "$JITSI_TAG" "$JITSI_REPO" "$WORK_DIR"
fi

source_commit="$(git -C "$WORK_DIR" rev-parse HEAD)"
if [[ "$source_commit" != "$JITSI_TAG_COMMIT" ]]; then
  echo "Unexpected Jitsi checkout $source_commit; expected $JITSI_TAG_COMMIT for $JITSI_TAG." >&2
  exit 1
fi

cd "$WORK_DIR"

if [[ "${SKIP_NPM_CI:-0}" != "1" ]]; then
  echo "Installing JavaScript dependencies for Jitsi $SDK_VERSION"
  npm ci --no-audit --no-fund
fi

# The autolinking manifest stores absolute paths, so regenerate it when the
# checkout has been moved (for example into a different build directory).
echo "Regenerating Android autolinking metadata"
npm run android-autolinking

# CMake stores absolute paths in .cxx; after moving the checkout its clean task
# would try to delete a directory at the old location.
echo "Clearing stale CMake caches"
npm run android-clean-cmake-cache

# react-native-device-info still ships an install-attribution dependency and
# optional Firebase/GMS IID hooks in its published POM. Jitsi's own SDK excludes
# those groups on its dependency, but the module's POM is generated separately,
# so they must be removed at the source before publishing.
readonly DEVICE_INFO_GRADLE="node_modules/react-native-device-info/android/build.gradle"
if [[ ! -f "$DEVICE_INFO_GRADLE" ]]; then
  echo "Missing $DEVICE_INFO_GRADLE after npm ci" >&2
  exit 1
fi
awk '
  /implementation "com\.android\.installreferrer:installreferrer:/ { skipping = 1; next }
  skipping && /^  }$/ { skipping = 0; next }
  !skipping { print }
' "$DEVICE_INFO_GRADLE" > "$DEVICE_INFO_GRADLE.tmp"
mv "$DEVICE_INFO_GRADLE.tmp" "$DEVICE_INFO_GRADLE"

# Gradle 8.14 rejects the sources JAR reading generated codegen output without an
# explicit task dependency. Upstream's release script has not been updated yet.
python3 - <<'PY'
from pathlib import Path

path = Path("android/build.gradle")
text = path.read_text()
needle = "    from android.sourceSets.main.java.source\n"
addition = "    dependsOn tasks.matching { it.name == 'generateCodegenArtifactsFromSchema' }\n"
if needle not in text:
    raise SystemExit("Missing jitsiAndroidSourcesJar source declaration in android/build.gradle")
if addition not in text:
    text = text.replace(needle, needle + addition, 1)

aar_needle = '''                    artifact("${project.buildDir}/outputs/aar/${project.name}-release.aar") {
                        extension "aar"
                    }
'''
aar_addition = '''                    artifact("${project.buildDir}/outputs/aar/${project.name}-release.aar") {
                        extension "aar"
                        builtBy tasks.matching { it.name == 'bundleReleaseAar' }
                    }
'''
if aar_addition not in text:
    if aar_needle not in text:
        raise SystemExit("Missing AAR publication artifact in android/build.gradle")
    text = text.replace(aar_needle, aar_addition, 1)

path.write_text(text)
PY

# HelmChatRisen is audio-only: shared-video playback backends are never used.
# Drop them from RN autolinking/codegen (so ExoPlayer/YouTube Java code is not
# compiled) and replace their JS imports with no-op components via Metro.
python3 - <<'PY'
from pathlib import Path

settings = Path("android/settings.gradle")
text = settings.read_text()
if "react-native-video" not in text:
    old_comment = "// Non-free RN modules, excluded when LIBRE_BUILD is set.\n"
    new_comment = (
        "// Modules excluded from the HelmChatRisen SDK build: non-free packages and\n"
        "// video playback backends that are unused in audio-only mode.\n"
    )
    needle = "    '@react-native-google-signin/google-signin'\n"
    replacement = (
        "    '@react-native-google-signin/google-signin',\n"
        "    'react-native-video',\n"
        "    'react-native-youtube-iframe'\n"
    )
    if old_comment not in text or needle not in text:
        raise SystemExit("Missing libre exclusion list in android/settings.gradle")
    text = text.replace(old_comment, new_comment, 1)
    text = text.replace(needle, replacement, 1)
    settings.write_text(text)

metro = Path("metro.config.js")
metro_text = metro.read_text()
marker = "helmchat-audio-only-video-stub"
if marker not in metro_text:
    old_require = "const { getDefaultConfig, mergeConfig } = require('@react-native/metro-config');\n"
    new_require = "const path = require('path');\n" + old_require
    old_resolver = """    resolver: {
        assetExts: assetExts.filter(ext => ext !== 'svg'),
        sourceExts: [ ...sourceExts, 'svg' ]
    }
"""
    new_resolver = """    resolver: {
        assetExts: assetExts.filter(ext => ext !== 'svg'),
        sourceExts: [ ...sourceExts, 'svg' ],
        // helmchat-audio-only-video-stub: shared-video playback is hidden by feature flags.
        resolveRequest: (context, moduleName, platform) => {
            if (moduleName === 'react-native-video') {
                return {
                    filePath: path.resolve(__dirname, 'patches/helmchat-audio-only/video.js'),
                    type: 'sourceFile'
                };
            }
            if (moduleName === 'react-native-youtube-iframe') {
                return {
                    filePath: path.resolve(__dirname, 'patches/helmchat-audio-only/youtube.js'),
                    type: 'sourceFile'
                };
            }

            return context.resolveRequest(context, moduleName, platform);
        }
    }
"""
    if old_require not in metro_text or old_resolver not in metro_text:
        raise SystemExit("Missing Metro config targets for the audio-only video stubs")
    metro_text = metro_text.replace(old_require, new_require, 1)
    metro_text = metro_text.replace(old_resolver, new_resolver, 1)
    metro.write_text(metro_text)

stub_dir = Path("patches/helmchat-audio-only")
stub_dir.mkdir(parents=True, exist_ok=True)
(stub_dir / "video.js").write_text("""/* helmchat-audio-only-video-stub */
import React from 'react';

// No-op replacement for react-native-video in the audio-only SDK.
class Video extends React.Component {
    seek() {}

    render() {
        return null;
    }
}

export default Video;
""")
(stub_dir / "youtube.js").write_text("""/* helmchat-audio-only-video-stub */
import React from 'react';

// No-op replacement for react-native-youtube-iframe in the audio-only SDK.
class YouTubeVideo extends React.Component {
    seekTo() {}

    getCurrentTime() {
        return 0;
    }

    render() {
        return null;
    }
}

export default YouTubeVideo;
""")

# ReactHostHolder registers the native video package directly, outside RN autolinking.
react_host = Path("android/sdk/src/main/java/org/jitsi/meet/sdk/ReactHostHolder.java")
holder_text = react_host.read_text()
video_package = "            new com.brentvatne.react.ReactVideoPackage(),\n"
if video_package in holder_text:
    holder_text = holder_text.replace(video_package, "", 1)
    react_host.write_text(holder_text)
elif "ReactVideoPackage" in holder_text:
    raise SystemExit("Unexpected ReactVideoPackage registration in ReactHostHolder.java")
PY

# HelmChatRisen only bundles the Jitsi notification sounds that its audio-only
# call UI can still play. Chat, lobby, reactions, recording/live streaming and
# E2EE are hidden or unused, and the SDK never references the WAV variants.
# Skip the pruned sounds in registerSound() as well, so react-native-sound does
# not log load failures for assets that are no longer packaged.
python3 - <<'PY'
from pathlib import Path

MARKER = "helmchat-audio-only-sounds"
KEPT_SOUNDS = [
    "asked-unmute.mp3",
    "joined.mp3",
    "left.mp3",
    "noAudioSignal.mp3",
    "noisyAudioInput.mp3",
    "outgoingRinging.mp3",
    "outgoingStart.mp3",
    "rejected.mp3",
    "ring.mp3",
    "talkWhileMuted.mp3",
]

gradle = Path("android/sdk/build.gradle")
gradle_text = gradle.read_text()
if MARKER not in gradle_text:
    includes = ",\n".join(f'                "{name}"' for name in KEPT_SOUNDS)
    old_copy = '''        copy {
            from("${projectDir}/../../sounds")
            include("*.wav")
            include("*.mp3")
            into("${assetsDir}/sounds")
        }
'''
    new_copy = f'''        // {MARKER}: only the files reachable in the HelmChatRisen call UI.
        copy {{
            from("${{projectDir}}/../../sounds")
            include(
{includes}
            )
            into("${{assetsDir}}/sounds")
        }}
'''
    if old_copy not in gradle_text:
        raise SystemExit("Missing Jitsi sound asset copy block in android/sdk/build.gradle")
    gradle.write_text(gradle_text.replace(old_copy, new_copy, 1))

actions = Path("react/features/base/sounds/actions.ts")
actions_text = actions.read_text()
if MARKER not in actions_text:
    anchor = "import { getDisabledSounds } from './functions.any';\n"
    kept_list = "\n".join(f"    '{name}'," for name in KEPT_SOUNDS)
    allowlist = f'''
// {MARKER}: pruned Jitsi assets must not be loaded at all.
const HELMCHAT_SOUND_FILES = new Set([
{kept_list}
]);
'''
    old_register = """export function registerSound(
        soundId: string, soundName: string, options: Object = {}) {
    return {
        type: REGISTER_SOUND,
        soundId,
        src: `${getSoundsPath()}/${soundName}`,
        options
    };
}
"""
    new_register = """export function registerSound(
        soundId: string, soundName: string, options: Object = {}) {
    if (!HELMCHAT_SOUND_FILES.has(soundName)) {
        // Return a no-op action so callers can dispatch it safely without loading a pruned asset.
        return {
            type: `${REGISTER_SOUND}_PRUNED`,
            soundId
        };
    }

    return {
        type: REGISTER_SOUND,
        soundId,
        src: `${getSoundsPath()}/${soundName}`,
        options
    };
}
"""
    if anchor not in actions_text or old_register not in actions_text:
        raise SystemExit("Missing registerSound targets in base/sounds/actions.ts")
    actions_text = actions_text.replace(anchor, anchor + allowlist, 1)
    actions_text = actions_text.replace(old_register, new_register, 1)
    actions.write_text(actions_text)
PY

mkdir -p "$LOCAL_MAVEN_REPO"
readonly MVN_REPO_URI="file:$(realpath "$LOCAL_MAVEN_REPO")"

echo "Building and publishing libre Jitsi $SDK_VERSION to $MVN_REPO_URI"
cd "$WORK_DIR/android"
export LIBRE_BUILD=true
export MVN_REPO="$MVN_REPO_URI"
./gradlew clean --console=plain
./gradlew assembleRelease --console=plain
./gradlew publish --console=plain

echo "Verifying POM metadata for non-FLOSS groups in $LOCAL_MAVEN_REPO"
if grep -RilE 'play-services|firebase|installreferrer|amplitude|giphy|google-signin' \
  --include='*.pom' --include='*.module' \
  "$LOCAL_MAVEN_REPO/com/facebook/react" \
  "$LOCAL_MAVEN_REPO/org/jitsi/react" 2>/dev/null; then
  echo "Non-FLOSS dependency metadata found in the local Maven repository." >&2
  exit 1
fi

echo "Verifying pruned sound assets in the published SDK"
cd "$WORK_DIR"
python3 - <<'PY'
import re
from pathlib import Path
from zipfile import ZipFile

gradle_text = Path("android/sdk/build.gradle").read_text()
block = re.search(
    r"helmchat-audio-only-sounds.*?include\((.*?)\)", gradle_text, re.DOTALL)
if block is None:
    raise SystemExit("Missing sound asset allowlist in android/sdk/build.gradle")
expected = set(re.findall(r'"([^"]+\.mp3)"', block.group(1)))
if not expected:
    raise SystemExit("Sound asset allowlist is empty")

aar = Path("android/sdk/build/outputs/aar/sdk-release.aar")
with ZipFile(aar) as archive:
    sound_entries = [
        name for name in archive.namelist()
        if name.startswith("assets/sounds/") and not name.endswith("/")
    ]
    actual = {Path(name).name for name in sound_entries}
    non_mp3 = sorted(
        Path(name).name for name in sound_entries if not name.endswith(".mp3")
    )

if actual != expected or non_mp3:
    missing = sorted(expected - actual)
    unexpected = sorted(actual - expected)
    raise SystemExit(
        "Unexpected SDK sound assets: "
        f"missing={missing}, unexpected={unexpected}, nonMp3={non_mp3}")
PY

echo "Jitsi $SDK_VERSION libre SDK is ready in $LOCAL_MAVEN_REPO"
