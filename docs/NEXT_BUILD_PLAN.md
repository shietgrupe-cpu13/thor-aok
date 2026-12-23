# Android touch and compatibility plan

The upstream menu, HUD, artwork, layout, command buttons and gameplay are the
reference. Preserve them. Do not add a mobile HUD, replacement menus, shortcut
rail or other visual redesign without an explicit request.

## Touch behavior

On single-screen Android during a match

- Tap a unit to select it. Tap terrain or a relevant target with a selection to
  use the existing contextual order path.
- Drag one finger to pan the camera.
- Hold briefly, then drag to draw the existing selection rectangle.
- Double tap a friendly unit to use the existing same-type selection behavior.
- Pinch and drag two fingers to zoom and pan. Lifting fingers after a pinch
  must not produce a tap.
- Placement and target aiming use the existing interface. Wall drawing retains
  the original drag behavior.

Menus, HUD controls, minimap, desktop input and the AYN Thor dual-screen
interface retain their upstream behavior.

## Android and verification

Keep cutouts outside the application window where supported and restore
immersive launcher flags after focus returns. Initialize the decor view before
requesting its insets controller. Keep private rotating diagnostics and the
launcher copy/share action.

Run the data-free gesture tests and the Android ARM64 Actions build. Verify
APK structure, ABI, signature and checksum. Physical testing should cover
selection, orders, camera movement, placement, the minimap, both landscape
orientations and pause/resume with legally supplied game data.
