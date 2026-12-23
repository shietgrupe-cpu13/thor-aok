# Android controls and data import

The launcher keeps the upstream game interface. Play is enabled when the installed
data version and rules file match. Choose data folder imports an existing
OpenAoK-data package. Convert game folder accepts an English HD installation or
a classic Conquerors-style Data/Bin layout through Android's folder picker.

Conversion uses the upstream HD archive writer or merges classic expansion
archives, then runs the table extractors and package
manifest generator. The Android build embeds Python and Pillow, builds the
genieutils DAT reader for ARM64, and uses a native palette lookup in place of
NumPy. Android does not run the desktop CMake or subprocess commands. No game
assets are shipped. Conversion needs space for the selected source files,
working archives, the generated package and staged installation. The launcher
shows each stage and permits cancellation before activation. Diagnostics can be
shared from the launcher or conversion result. Existing saves and other files
are carried into the staged installation.

Mobile uses a one-finger drag to pan and hold then drag to select. Classic
uses a one-finger drag to select. Two fingers tapped together cancel placement
or targeting, or clear the selection. Two fingers dragged pan and pinched
zoom. Touch settings and optional shortcut rail settings persist. The rail can
be moved, collapsed, scrolled and resized in the game. Hold a group shortcut
to assign the current selection.

HD requires the English string file and resources/_common folders used by the
desktop converter. Classic data requires the Conquerors DAT, packed archives,
fonts and Bin/en/language.dll. Optional expansion archives, English language
overlays, campaigns and music are copied when present. Imported data is verified
before activation.

The isolated smoke APK includes a test activity for running the same converter
against private staged test data. This activity and debuggable access are absent
from the production APK. SAF selection still requires a device interaction.

Use Manage Documents/OpenAoK in the launcher to select the Android Documents
folder or its OpenAoK subfolder. The launcher creates OpenAoK when necessary
and syncs saves, recordings, scenarios, AI, campaigns, profiles and diagnostics
before play and after returning. Mods are stored in a separate editable folder.
The upstream engine does not currently load arbitrary mods from that folder.

Synchronization preserves both versions when a file changed on both sides.
Conflict copies retain the original extension. Files deleted on one side can
be restored from the other side. Remove both copies to delete a synced file.
Logs are exported from the app. Stop syncing in the launcher to revoke the
folder grant without deleting either copy.
