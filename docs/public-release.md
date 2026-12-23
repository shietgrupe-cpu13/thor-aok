# Android public release preparation

Public APKs use `AoKmobileNN.apk`, starting at `AoKmobile01.apk` and increasing
by one for each public release. CI's internal artifact is `ThorAoK-arm64.apk`.
The production package is
`de.harmssi.thoraok`. Android displays the version name from
`android/release.properties` plus the Android workflow run number. CI adds
that number to `versionCodeBase` for the integer version code. Keep the base
and the workflow's numbering increasing across releases. A rerun of the same
workflow run keeps its version.

Use the persistent release signing key in the Android workflow. An in-place
update requires the same package and signing certificate. Keep the signing
key and password backed up securely. A separately signed installation cannot
be updated with this key. Never uninstall or clear an existing installation
to work around a signature mismatch without the owner's explicit consent.

For a public release, build the exact tagged commit with the Android workflow,
verify its signer and SHA-256, and publish the renamed APK and checksum together
on the GitHub release. Use a stable version name in release.properties.

The launcher displays terms once per terms revision. Acceptance and folder
access are stored in app preferences and survive an in-place update. Clearing
app data or reinstalling removes that acceptance. Increment
`ReleaseInfo.TERMS_REVISION` only when the terms change. The About screen
includes project credits and bundled license notices.

On first acceptance, the launcher offers to set up player files. Choose the
device's Documents folder in Android's picker. The app creates OpenAoK inside
that folder and syncs player files there. Android requires a user-selected
directory grant. Setup can also be opened later from Manage Documents/OpenAoK.
The shared folder remains available for editing and is not removed when
syncing is stopped.

Before tagging a public release, verify the exact CI artifact, signature,
version, first-run acceptance, update behavior, Documents folder creation and
conflict handling on an ARM64 device. Test game startup and gestures with
legally obtained data. Review attribution and terms before publishing.
