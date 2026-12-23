"""Write build metadata from the verified APK's tool output."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys

folder = Path(sys.argv[1])
badging = (folder / "apk-badging.txt").read_text(encoding="utf-8")
signing = (folder / "signing.txt").read_text(encoding="utf-8")
package = re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']*)'", badging, re.M)
cert = re.search(r"Signer #1 certificate SHA-256 digest: ([0-9a-fA-F]+)", signing)
if not package or not cert:
    raise SystemExit("Missing package or signing information")
metadata = {
    "commit": subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip(),
    "package": package[1], "versionCode": package[2], "versionName": package[3],
    "signerSha256": cert[1].lower(),
    "apkSha256": hashlib.sha256((folder / "ThorAoK-arm64.apk").read_bytes()).hexdigest(),
    "abi": "arm64-v8a",
}
(folder / "build-metadata.json").write_text(json.dumps(metadata, indent=2) + "\n", encoding="utf-8")
