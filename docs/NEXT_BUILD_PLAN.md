# Next Android build — mobile-first single-screen experience

Status: approved for implementation by the fork owner; implementation and device verification pending.
Target: one integrated ARM64 testing APK containing all work packages below. Do not deliver a series of partial APKs as the final result. Use small, independently reviewable commits and intermediate CI checks during implementation.

## 1. Baseline and scope

- Start from the fork's current main, read AGENTS.md, CONTRIBUTING.md, docs/mobile-baseline.md, and README.md. Record the exact starting commit and existing Android CI baseline.
- This fork derives from harmssi/thor-aok, which in turn uses OpenAoK. The upstream README describes a two-screen AYN Thor command deck, controller mappings, and existing touch input. Single-screen mode currently falls back to the original OpenAoK interface. Audit actual code before changing it; do not assume any feature is absent or complete.
- Focus on normal Android phones/tablets, especially a single-screen Poco X7 Pro in landscape, while preserving AYN Thor dual-screen and desktop paths.
- Adapt the fork's existing open-source presentation and command interfaces; create an original mobile layout, not a replica of a proprietary interface. Do not bundle or recreate commercial assets, change simulation rules, convert new assets, or modify the existing user-supplied data format.
- Keep attribution, licenses, game data import compatibility, deterministic simulation, and existing save/network behavior intact. Retain the baseline application ID for this test cycle unless an explicit migration decision is made; document signing/update compatibility.

## 2. Work package A — display, fullscreen and safe areas

- Audit Android GameActivity, CopyActivity, the manifest, SDL Java/native glue, renderer, menu coordinate calculations, and the Thor presentation lifecycle. Map actual display size, physical drawable size, SDL logical size, density, safe insets and input coordinate transforms.
- Implement immersive landscape gameplay and an immersive full-window main menu: hide system bars using appropriate supported APIs, restore immersive state on resume/focus, respect user system gestures and avoid permanent trapping. Keep the folder picker/system dialogs normal. Handle Android API 29 through the current target SDK 36 and its edge-to-edge behavior.
- Support both landscape directions, cutouts/notches and rounded corners, gesture navigation and three-button navigation, phones without a notch, and tablets. Recompute usable bounds when orientation, window, inset, display, or surface size changes. Draw noninteractive background into permissible cutout areas; keep all text, buttons and vital minimap/HUD targets within the safe usable area. Provide a safe-area mode setting (Auto default, conservative safe mode, expanded background where permitted). Never guess a specific notch size.
- Use native drawable aspect ratio for the battlefield and responsive menu layout instead of stretching a fixed 4:3 or 16:9 viewport. Preserve aspect of artwork, glyphs, tiles and sprites. A cover-style menu background may crop nonessential edges, but interactive menu content must never be clipped or cropped. Keep coordinate conversions consistent for rendering, hit-testing, mini-map and camera.
- Verify no accidental black borders, distortion, offsets, hidden buttons, surface corruption or duplicate resize loops on standard 16:9, 19.5:9/20:9 phones, taller tablets and notch/no-notch configurations in both landscape directions. Verify pause/resume, foreground return, navigation bar reveal, and external-display connect/disconnect.

## 3. Work package B — responsive menus and Android launcher

- Audit every existing screen, including launch/import, main menu, settings, single-player, skirmish setup, multiplayer setup where available, pause/options, dialogs, save/load and return to menu.
- Refactor layouts into responsive anchors/containers with proportional spacing and sensible minimum sizes; adapt long labels and language changes, scale text legibly, scroll overflowing lists/forms, and keep confirmation controls reachable. Do not merely scale all pixels equally.
- Make game menus visually fill the landscape window with an original mobile-friendly layout using permitted existing project resources. Preserve navigation and existing options; no dead buttons.
- Ensure setup widgets (map lists, civilization, AI choices and any existing options) are usable by touch. Preserve importer validation and avoid requiring a reimport after a normal update.
- Add a mobile settings section for display, UI scale, control mode, camera sensitivity, zoom sensitivity, edge scrolling, HUD and shortcut rail options. Save validated preferences, restore them after relaunch, and offer Reset to defaults. Keep desktop controls and existing settings compatible.

## 4. Work package C — touch input and camera

- Trace SDL touch events, any synthesized mouse events, engine selection/command paths, minimap, placement, controller bindings and src/thor/Thor.cpp. Create an input capability matrix before implementation and reuse existing engine actions wherever possible.
- Build one explicit gesture state machine with pointer IDs, touch slop in density-aware units, timestamps, cancellation, and consistent UI-versus-world input ownership. Consume synthesized duplicates; never execute both touch and emulated mouse actions. A completed gesture may issue at most the intended action.
- Mobile default: tap a selectable entity to select it; tap valid terrain/target with a selection to issue context-appropriate movement, gather, attack, repair or interact orders through existing command paths. Friendly selection and explicit command modes must remain unambiguous. Tapping empty terrain without selection must not issue an order.
- Double tap a selectable unit to select its nearby visible same-type friendly units; use time and distance thresholds and suppress unrelated duplicate commands. Make this behavior configurable if it conflicts with existing bindings.
- One-finger drag on empty terrain pans camera after threshold, never accidentally places a building or issues movement. Explicit selection mode or a dedicated selection button enables drag-box selection. Show a selection rectangle and do not pan simultaneously. Provide toggle for additive selection and queued orders using engine-supported modifiers.
- Two-finger pinch zooms around the gesture midpoint with bounded zoom and stable map anchoring; optional two-finger pan. Transitioning between pointer counts must not produce clicks/orders. Handle motion cancellation, HUD overlaps, rapid pointer changes and backgrounding safely.
- Long press opens a compact contextual action/help interface where appropriate, not destructive commands. Prevent long-press from emitting the original tap as well.
- Building placement: visible preview, valid/invalid placement feedback, explicit cancel, deliberate confirmation, clear handling of pinch/pan while placing. Preserve engine validation and resources.
- Make minimap tap and drag reliably recenter camera; no click-through into world. Add adjustable pan/zoom sensitivity, bounded zoom, optional edge scrolling (off by default on touch phones) and mouse/gamepad-friendly controls. Preserve controller bindings and desktop input. Implement Mobile and Classic control profiles with a persistent setting.
- Add focused synthetic gesture tests with no copyrighted data: tap, drag, double tap, long press, selection, multi-touch transitions, pointer cancellation, UI ownership, duplicate events and transformed coordinates. Include expected exact action count.

## 5. Work package D — integrated single-screen HUD and shortcut controls

- Reuse the existing engine and Thor command-deck action pathways. Design an original compact in-game HUD for phones, alongside the existing dual-screen and classic paths. Automatically select single-screen Mobile when there is no usable external deck display; retain user overrides and safe fallback if a second display disappears.
- Show resource totals, population, age, selected unit/building info, production queue, available command controls, and minimap; compact or collapse ancillary panels rather than obscuring the battlefield. Preserve available commands and engine eligibility/disabled conditions, dynamic build/train/research actions, queue cancellation, tooltips and confirm destructive actions.
- Make touch targets comfortably accessible (target about 48 dp where possible), support scaled UI, landscape mirroring/handedness where practical, and ensure panels fit the safe area. Use original mobile layouts; any user-loaded data/icon rendering remains through existing legal data paths, with no assets added to the repo.
- Provide a collapsible, movable and vertically scrollable shortcut rail; support groups 1–10 if supported by engine, extending only UI/input mappings where necessary, with hold/store, tap/recall, optional second tap to center; include idle villager, idle military, Town Center, selection box, stop, guard and other commands that actually exist. Do not invent unavailable simulation orders. Label unsupported actions honestly rather than rendering inert controls.
- Minimap and HUD must never intercept gameplay touches outside their hit regions; handle multi-touch safely. Persist HUD scale/position, rail opacity and collapsed state. Include show/hide shortcut rail and reset layout.
- Verify complete phone gameplay loop without physical controller: selecting, issuing orders, training, constructing, queueing, minimap movement, zoom, groups, pause/resume, exit/re-enter. Verify classic and dual-screen modes still function.

## 6. Work package E — measured performance and reliable lifecycle

- Capture comparable baseline / final metrics on the same hardware, map/settings, duration and resolution. Record median FPS, 1% low or frame-time percentile (define method), frame time, memory RSS/PSS and startup/skirmish loading times. Avoid expensive per-frame allocations, unnecessary layout recalculations, excessive JNI traffic and redundant rendering; optimize only measured bottlenecks.
- Provide an optional FPS cap (30/60/unlimited or validated supported choices), optional render-resolution scale where the renderer permits it, and an optional lightweight performance overlay. Visual scaling must not alter touch mapping or simulation timing. If device refresh rate limits a choice, document actual behavior.
- Test background/foreground, orientation change, surface recreation, OS memory pressure, return to launcher and repeated skirmish starts. Preserve state when supported and clean resources on exit. Do not trade determinism or correctness for FPS.
- No claims of measured improvement without comparable measurements; record unavailable device measurements explicitly.

## 7. Work package F — diagnostics

- Add accessible Copy/Share Diagnostics actions for startup/import, match startup, runtime and optional performance measurements. Use app-private storage, bounded/rotating logs, Android share sheet, and no broad storage permissions. Keep a startup log available when the engine fails before menu creation (launcher path).
- Include build/commit metadata, Android/device model, ABI, renderer/SDL information, display/drawable/logical dimensions, safe inset values, selected display/control mode, active profile, startup stages, error messages and opt-in performance metrics. Never include credentials, personal paths, player chat, commercial game files, unrelated logs, or device identifiers. Redact sensitive path components.
- Make diagnostics readable by users and developers, and verify sharing works with and without an active match. Never require enabling an always-on high-overhead debug mode.

## 8. Verification matrix and regression gates

| Gate | Required evidence |
| --- | --- |
| Source integrity | Small commits, no game data or newly recreated commercial assets, attribution intact, documented preference defaults |
| Layout | Automated geometry/hit-test cases with synthetic insets and resolutions; screenshots of launcher/menu/setup/gameplay/pause on representative available displays |
| Input | Automated gesture regression tests with action-count assertions; actual touch interaction results on an ARM64 phone where available |
| Compatibility | Existing desktop builds/checks and classic/Thor path checks; data import and save/load checks with legally supplied data when available |
| Simulation | No deliberate simulation change; run existing determinism checks according to AGENTS.md / CONTRIBUTING.md with lawful data, never bless unexplained golden hash changes |
| Performance | Same-scenario baseline/final measurements if device available; honest limits otherwise |
| Android CI | Exact final commit passes ARM64 build, APK structure, ABI, signature, badging and artifact upload; SHA-256 recorded |

Regression tests should demonstrate a failure on the old behavior where feasible, then pass with the fix. Add targeted data-free host tests to CI and make missing test discovery an error. Do not fake device checks or equate compilation with working gameplay. Use a checklist distinguishing implemented, compiled, host-tested, device-verified and blocked.

## 9. Build and delivery protocol (Watch Guard)

1. Work in a dedicated implementation branch from current origin/main (e.g. mobile/next-build). Keep the plan on main; report exact source commit. No force pushes, destructive resets or unrelated upstream merge in this milestone.
2. Implement A–F in dependency order and keep the checklist updated. Use small commits and focused tests; all six work packages belong in the integrated next testing build. If any item is technically blocked, record cause, evidence, attempted resolution and closest safe fallback; do not silently remove it or declare completion.
3. Use GitHub Actions as the primary compiler, not lengthy local Android builds. Preserve the pinned toolchain and dependency integrity verification in .github/workflows/android.yml. Trigger CI via PR or workflow_dispatch for the exact branch/commit. Avoid duplicative full builds per trivial edit; use fast focused checks during development and one final integrated ARM64 CI build plus repair reruns as needed.
4. Watch each commissioned run to completion (gh run list --workflow android.yml, gh run watch RUN_ID --exit-status, gh run view RUN_ID --log-failed). Inspect the exact failing step, fix root cause, rerun, and continue autonomously. A green job with zero tests, missing artifacts, wrong commit, or unverified APK does not count.
5. Verify APK using tools/verify_android_apk.py, apksigner, aapt ABI and badging checks. Upload installable APK, SHA256SUMS, and metadata including commit SHA, version, package and signing fingerprint. Use an unambiguous next-build artifact name. Keep signing keys out of Git; if CI uses a different debug cert from baseline, disclose potential uninstall/data-loss risk and offer a safe migration or stable test signing route; never silently delete app data.
6. Open a PR with full changelog, test evidence, screenshots if available, known gaps and final successful Actions URL. Do not merge if mandatory regression/CI gates failed. Keep pending physical-device acceptance visible; do not claim release readiness without it.
7. Provide final APK artifact link, exact run/commit SHA, package/version, checksum, install/update notes, completed feature checklist, and a short phone verification script. Download the artifact to E:\forkopenAoK\dist\next-build\ on the user's local Windows environment when available; verify hash before handing off. Do not publish an official release without separate authorization.

## 10. Completion definition

One integrated, installable ARM64 testing APK with implemented A–F and a successful exact-commit CI run. Device acceptance is a separate explicitly tracked requirement. The next-build handoff must identify anything not implemented or verified, including device-dependent tests. Continue from failure to repair to rerun without pausing for routine permission or progress acknowledgments; only stop for genuinely unavailable credentials, inaccessible hardware/data, a destructive decision, or an unresolved blocker that cannot be worked around safely. 
