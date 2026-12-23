# Mobile baseline

The fork starts from upstream commit
`97f49a97b484137dc559144947845a6e3a5bf831`. Engine sources, Android application
code, controls, and asset conversion remain at that revision. The baseline
changes CI, dependency integrity checks, and development documentation.

## Architecture

| Area | Responsibility |
| --- | --- |
| `src/` | C++20 engine, simulation, rendering, audio, networking, and platform support |
| `src/verify/` | Headless verification scenarios |
| `src/thor/` | Existing second screen interface |
| `android/app/src/main/` | Android launcher, SDL Java glue, resources, and manifest |
| `android/app/jni/` | CMake build of the engine as libmain.so |
| `tools/data/` | Preparation of user supplied game data |
| `third_party/` | Vendored libraries with their own notices |

The Android build targets arm64-v8a, requires Android 10 or later, and compiles
against API 36. The current application ID is `de.harmssi.thoraok`. It is retained
for baseline compatibility. A distinct application ID and signing key should
be chosen before distributing an independent app. The APK contains no game data.

## Build requirements

Use JDK 21, Android SDK platform 36, build tools 35.0.0, NDK
28.2.13676358, and SDK CMake 3.31.6. The Gradle wrapper pins Gradle 8.13.
The dependency script downloads SDL 2.32.10 and FreeType 2.13.3 and checks
archive hashes on download. A clean build can be made with

```sh
bash android/fetch_deps.sh
cd android
./gradlew assembleRelease --no-daemon --max-workers=4
python3 ../tools/verify_android_apk.py app/build/outputs/apk/release/app-release.apk
```

The workflow also verifies the APK signature and manifest ABI and uploads the
APK, badging, and SHA-256 checksum. The baseline uses debug signing when no
release key is supplied. Android requires matching signing keys for upgrades.
Upstream sets the version code from the current minute, so separate builds
can differ in bytes even with identical source and tools. The build inputs
are pinned, but byte identical output is not guaranteed.

## Upstream sync

The local clone has `origin` pointing to the fork and `upstream` pointing to
harmssi/thor-aok. To review updates manually, start with a clean working tree

```sh
git fetch upstream
git switch -c sync/review origin/main
git merge upstream/main
git push -u origin sync/review
gh pr create --base main --head sync/review
```

The weekly workflow opens a PR when upstream has new commits and dispatches
the Android workflow on its branch. It requires repository settings that
allow Actions to create pull requests. Resolve merge conflicts manually on a
review branch. Check CI before merging. The workflow never merges into main.
