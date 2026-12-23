# Development rules

## Scope

This fork targets independent mobile-first development. Keep changes small and
reviewable. The initial baseline preserves upstream gameplay, controls, and asset
conversion. Change those areas only when explicitly requested.

Keep the upstream menus, in-game HUD, artwork, layout, and command buttons.
Mobile work is limited to touch gestures, Android display compatibility,
diagnostics and build verification unless the owner explicitly requests a UI change.

## Source and attribution

Keep upstream commits, LICENSE, NOTICE, THIRD_PARTY_NOTICES.md, and LICENSES/
intact. Retain third-party notices when changing dependencies. Never commit
commercial game data, extracted assets, signing keys, or credentials.

Android release builds use the persistent signing key in GitHub Actions secrets.
Keep the key and its password backed up securely. Never regenerate or replace
them for routine builds. A different certificate prevents in-place updates.

## Architecture

The engine is C++20 under src/. Android wraps it in an SDL activity and builds
libmain.so with CMake under android/app/jni/. Java launcher code lives under
android/app/src/main/. The native simulation uses fixed point and deterministic
ordering. Keep UI code outside simulation state and follow CONTRIBUTING.md.

## Build and verification

Use the versions in android/app/build.gradle and the Android workflow. Fetch
native dependencies with bash android/fetch_deps.sh. Build from android/ with
./gradlew assembleRelease --no-daemon --max-workers=4. Verify the result with
python3 tools/verify_android_apk.py on the APK and the SDK apksigner.

For changes affecting simulation, run bash tools/check_determinism.sh before
and after the change with legally obtained game data prepared as described in
README.md. Add a focused regression check for changed behavior and demonstrate
that it detects the original defect. Never update the golden hash without an
intended simulation change and an explanation.

For mobile changes, verify the relevant Android behavior on an ARM64 device
when available. Record device and OS, steps, and results. Report checks that
could not be run and why.

## CI monitoring

After pushing, inspect the Android baseline run for the exact commit with
gh run list --workflow android.yml and gh run view RUN_ID --log-failed.
Confirm the ARM64 APK verification and artifact upload passed. Investigate
failures before merging. Preserve the run link and any device verification
results in the PR.

## Upstream synchronization

Fetch upstream main and merge it into a review branch. Resolve conflicts with
attribution and local changes in mind. Review the sync PR and its Android build
before merging. The scheduled sync workflow proposes updates and stops on
conflicts. See docs/mobile-baseline.md for commands.

## HD integration

Work on \`integration/openaok-hd\` until the owner approves a stable merge.
Read \`docs/openaok-hd-integration.md\` before changing engine or conversion code.
Keep a record of actual host and device checks. Monitor the exact pushed commit
in the Android workflow and investigate failures before delivering artifacts.
Do not claim full HD compatibility from a build or a selectable civilization.
