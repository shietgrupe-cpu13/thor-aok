"""Check the packaged native libraries in an Android ARM64 APK."""

import argparse
import re
import struct
import zipfile


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk")
    args = parser.parse_args()

    with zipfile.ZipFile(args.apk) as apk:
        bad_entry = apk.testzip()
        if bad_entry:
            raise SystemExit(f"Corrupt APK entry: {bad_entry}")
        notices = {"assets/legal/LICENSE", "assets/legal/NOTICE",
                   "assets/legal/THIRD_PARTY_NOTICES.md", "assets/legal/LICENSES/LGPL-2.1.txt",
                   "assets/legal/LICENSES/GPL-3.0.txt"}
        missing_notices = notices.difference(apk.namelist())
        if missing_notices:
            raise SystemExit(f"Missing bundled notices: {sorted(missing_notices)}")
        libraries = [
            name for name in apk.namelist()
            if re.fullmatch(r"lib/[^/]+/[^/]+\.so", name)
        ]
        required = {"lib/arm64-v8a/libmain.so", "lib/arm64-v8a/libSDL2.so",
                    "lib/arm64-v8a/libconverter.so", "lib/arm64-v8a/libpython3.13.so"}
        missing = required.difference(libraries)
        if missing:
            raise SystemExit(f"Missing native libraries: {sorted(missing)}")
        for name in libraries:
            if not name.startswith("lib/arm64-v8a/"):
                raise SystemExit(f"Unexpected ABI: {name}")
            with apk.open(name) as library:
                header = library.read(20)
            if (len(header) < 20 or header[:5] != b"\x7fELF\x02"
                    or header[5] != 1 or struct.unpack_from("<H", header, 18)[0] != 183):
                raise SystemExit(f"Expected little endian ARM64 ELF: {name}")
        print(f"Verified {len(libraries)} ARM64 native libraries")


if __name__ == "__main__":
    main()
