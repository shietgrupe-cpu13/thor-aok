# Next build audit

Starting commit `083ba934224abb568f1d1877fa357103281fc553`. The prior verified
ARM64 build is [run 51247323566](https://github.com/shietgrupe-cpu13/thor-aok/actions/runs/51247323566)
at `3a4e4a8953fdde948d06ca1a94b35b2e25666aa6`.

## Existing paths

| Area | Existing behavior | Reuse |
| --- | --- | --- |
| Display | SDL window scales a fixed game texture to fit; menus use 800 by 600 | Window coordinate transforms and SDL renderer |
| Android | SDLActivity owns the surface; CopyActivity validates imported data | Keep import format and SDL lifecycle |
| Second screen | ThorScreens owns a Presentation and ThorDeck | Thor snapshot, command dispatch and minimap |
| Touch | hal/Touch converts SDL fingers to mouse events, holds right click, drags select, two fingers pan and pinch | Preserve Classic behavior and reuse Pointer and InputManager |
| Selection | InputManager owns selection, placement and contextual orders | Route through its existing click paths |
| Settings | Core::Profile reads and writes validated options | Extend preferences without changing saved games |
| Performance | Main loop has FPS and optional timing counters | Keep fixed simulation step and reuse timing |

## Input capability matrix

| Input | Classic | Mobile target |
| --- | --- | --- |
| Tap | Left click | Select or context order when a local selection exists |
| Double tap | SDL double click | Select nearby visible friendly units of the same type |
| One finger drag | Selection box or wall | Pan, or box in explicit selection mode |
| Hold | Right click | Context help |
| Two fingers | Pan and zoom | Pan and anchored zoom, suppress clicks after transitions |
| Minimap | Original panel or deck | HUD owned tap and drag |
| Controller and mouse | Existing mappings | Retain existing mappings |

The connected device reports model 2412DPC0AG, API 37, ARM64, 1220 by 2712
physical pixels and density 520. The installed app uses the baseline package ID.
Device acceptance requires a matching signing key or an explicitly approved
migration. No app data is removed during verification.
