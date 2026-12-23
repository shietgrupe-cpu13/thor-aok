# OpenAoK HD integration

## Revisions and scope

The integration branch starts at stable \`75bb1a1b4a258d69d1e62a3d0f95abd91b2e69dd\`.
The audited references were

- Android upstream \`97f49a97b484137dc559144947845a6e3a5bf831\`
- Original engine \`3dc1c63ed82e382354f951720b1e800c0f575f91\`
- OpenAokHD \`33003f61cee7b1cb405492f9bc84ba52b35e91b8\`

The Android upstream is an ancestor of the stable fork. Git reports no common
ancestor between the HD reference and the stable history. Changes are ported
selectively. The Android launcher, signing, application ID, touch controls and
original in-game interface remain the foundation.

## Compatibility matrix

| Area | Integration | Verification and limits |
| --- | --- | --- |
| DAT | Select x1/TC or x2/Cysion from the supplied HD folder | Host dumper read 19 and 32 records respectively, including Gaia. Android conversion requires device verification. |
| Civilizations | Lobby and tech tree use loaded civ count, localized names and AI symbols | 31 playable entries in the tested DAT. Individual bonuses and every unit remain unverified in gameplay. |
| Technologies | Port HD unique-unit availability handling | Uses DAT effects and selected HD availability fixes. Requires per-civ gameplay checks. |
| Resources | Port farm reseeding and worker return-to-resource behavior | Host gathering regression passed. Device gathering checks remain required. |
| Maps | Merge expansion scripts and definitions, expose available named maps | Host map-script checks passed on supplied HD files. Individual maps and all script directives require runtime checks. |
| AI | Add expansion vocabulary, load expansion and scenario AI files | Parser and AI behavior are incomplete for some UserPatch directives. Full matches remain unverified. |
| Campaigns | Convert validated HD CPX2 tables and scenario headers, import classic containers | All seven supplied CPX2 containers converted on host. Host parsed 59 scenarios in 11 campaigns. Trigger execution and progression still require gameplay verification. |
| Artwork | Overlay numbered expansion SLP/WAV members in converted archives | Requires visual and audio checks. No commercial assets are bundled. |
| Localization | Continue using supplied English strings | Other languages and fallback coverage remain unverified. |
| Rendering and pathfinding | Keep existing Android renderer and pathfinding | HD water effects, redesigned HUD and desktop UI are intentionally excluded. Further simulation fixes need targeted verification. |
| Saves | Retain existing save and imported-data locations | Version 12 worker layouts are migrated on read. Host save round-trip passed. Cross-version device saves and expanded scenarios require testing. |

The reference contains some AI actions and facts implemented as no-ops. Their
presence in the parser does not establish support. Expansion-specific victory
modes and all scenario triggers are not yet verified or fully ported. A
successful APK build is not evidence of full HD compatibility.

## Verification

Run \`python tools/tests/test_hd_expansions.py\` and
\`python tools/tests/test_mobile_converter.py\`. The former uses synthetic
fixtures and requires no commercial data. Use the legally supplied game data
for the full \`tools/check_determinism.sh\` and expansion play tests. Record the
exact commit, data edition, results and device before declaring a release.

The Android workflow builds the integration branch with the existing signing
secrets and compiler cache. Test artifacts are for installation over the
existing application. Keep production releases and stable branches unchanged.

## Test evidence

The supplied HD data was converted on the host using the Android conversion
pipeline and native helpers. Manifest sizes and CRCs passed for 127 files.
The host verified 31 playable civ initializations, gathering, map scripts,
campaign parsing, and a save round-trip. Construction, drop-off, production,
technology and combat checks also passed with the HD data.

The classic baseline reproduced the deterministic reference hash
`e3ee8d61ecf85d23` at tick 3000 using a host build without LTO. The full
host suite did not complete within the available test time. An Android
installation over the existing package retained app data and reached an
initialized classic game world. HD gameplay, campaign progression, AI matches,
touch interaction and visual quality still need physical device testing.

The HD scenario reader detects the additional building-disable slots found in
the supplied campaigns. This is a parsing check, not proof that every trigger
or scenario mechanic executes correctly.

A version 12 save produced by the stable host executable was loaded and
rendered successfully by the integrated host executable. The HD AI script
check remains failing because the supplied scripts use unsupported UserPatch
facts, actions and strategic numbers. Some HD research symbols now bind to
verified DAT technology IDs. The remaining script errors must be resolved
before claiming complete AI compatibility. The reference also implements
several of these keywords as no-ops.
