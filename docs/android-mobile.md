# Android controls and data import

The launcher keeps the upstream game interface. Play appears when the installed data
version and rules file match. Choose data folder imports an existing OpenAoK-data
package. Convert Age of Empires II HD folder accepts the user's own English HD
installation through Android's folder picker.

Conversion uses the upstream HD archive writer, table extractors and package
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

The converter currently expects the HD English string file and the
resources/_common folders used by the desktop converter. The optional music
folder is copied when present. Imported data is verified before activation.
