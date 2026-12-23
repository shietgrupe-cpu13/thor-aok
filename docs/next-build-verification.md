# Next Android build

Source baseline was `083ba934224abb568f1d1877fa357103281fc553`. The audit and
input capability matrix are in [next-build-audit.md](next-build-audit.md).
The final Actions run and device acceptance status are recorded in the PR.

## Changes and checks

| Package | Implementation | Verification |
| --- | --- | --- |
| A | Immersive windows, cutout aware HUD and menus, aspect based game frame | Geometry host checks; device rotation and bars pending |
| B | Mobile home menu, safe scaling of existing screens, persistent mobile settings, launcher actions | Android build and device navigation pending |
| C | Pointer ownership, pan, pinch, box, additive selection, double tap, explicit placement confirmation | Gesture host checks; real touch pending |
| D | Compact HUD, command and queue controls, minimap, shortcut rail, classic and second display fallback | Android build and gameplay acceptance pending |
| E | Frame limits, render scale, opt in frame timing and loading metrics, lifecycle input cancellation | Host checks and CI; comparable device measurements pending |
| F | Private rotating stage log, copy and share report, build and display metadata | Android build and device sharing pending |

The engine retains four control groups. The mobile rail exposes those groups.
The display setting defaults to automatic. Automatic uses a secondary display
when a Presentation can be attached, otherwise the mobile HUD. Classic keeps
the original interface. The application ID and data version remain unchanged.

## Verification

The host checks compile and execute the gesture state machine and Java geometry
without game data. They cover taps, double taps, hold, pan, box, pointer
transitions, cancellation, aim, cutouts, landscape reversal and map fractions.
CI also checks APK structure, ARM64 ELF libraries, signature and manifest.

Simulation, save and network source files are unchanged. The full determinism
gate requires legally supplied game data, which is absent from this workspace.
Run `bash tools/check_determinism.sh` after preparing your own data. Do not
change the golden hash for this build.

## Phone acceptance

1. Check the installed app's signing certificate before updating. A CI debug
   certificate may differ. Keep existing app data and use a separately signed
   build with the matching key if an in place update is required.
2. Open the launcher and check settings, diagnostics copy and share, folder
   import and existing data detection.
3. Rotate both ways. Reveal and dismiss system bars. Check the menu, setup,
   pause and HUD for clipping and touch offsets.
4. Start a skirmish. Select, order, pan, pinch, box select, use groups and the
   minimap, queue production, preview and cancel or confirm placement.
5. Background and resume, save and load, exit and start another match. Check
   classic mode and a second display if available.
6. With performance enabled, compare the same map, settings, resolution and
   duration before and after. Record median and P99 frame time, PSS, RSS and
   loading time. No performance improvement is claimed without that comparison.
