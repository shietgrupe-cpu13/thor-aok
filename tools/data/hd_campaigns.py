"""Convert player-supplied HD campaign containers into the engine's CPN format."""
import struct
import zlib
from pathlib import Path


def u32(data, offset):
    return struct.unpack_from("<I", data, offset)[0]


def read_cpx2(data):
    """Read the variable-width HD table of contents using its scenario offsets."""
    if data[:4] != b"2.00":
        raise ValueError("Unsupported HD campaign version")
    first = data.find(b"1.21")
    if first < 12 or first > 65536:
        raise ValueError("HD campaign has no scenario table")
    for at in range(12, first - 11):
        count = u32(data, at)
        if not 1 <= count <= 64 or u32(data, at + 8) != first:
            continue
        try:
            pos, entries = at + 4, []
            for _ in range(count):
                size, offset = struct.unpack_from("<II", data, pos)
                pos += 8
                fields = []
                for _ in range(2):
                    length = struct.unpack_from("<H", data, pos)[0]
                    pos += 4  # Length and two bytes of HD string metadata.
                    if length > 512 or pos + length > len(data):
                        raise ValueError("Invalid campaign name")
                    fields.append(data[pos:pos + length].decode("utf-8", "replace"))
                    pos += length
                if size < 32 or offset + size > len(data) or data[offset:offset + 4] != b"1.21":
                    raise ValueError("Invalid scenario bounds")
                if not fields[1].lower().endswith(".scx2"):
                    raise ValueError("Invalid scenario filename")
                entries.append((offset, size, fields[0], fields[1]))
            if pos != first or any(a[0] + a[1] > b[0] for a, b in zip(entries, entries[1:])):
                continue
            return entries
        except (ValueError, struct.error):
            continue
    raise ValueError("Invalid HD campaign table")


def normalize_scenario(data):
    """Set the plain-header size omitted by HD's SCX2 container."""
    if data[:4] != b"1.21" or len(data) < 53:
        raise ValueError("Unsupported HD scenario")
    if u32(data, 4) != 0:
        return data
    instructions = u32(data, 16)
    if instructions > len(data) - 52:
        raise ValueError("Invalid HD scenario instructions")
    packed_at = 52 + instructions
    inflater = zlib.decompressobj(-15)
    inflated = inflater.decompress(data[packed_at:], 128 * 1024 * 1024)
    if not inflater.eof or len(inflated) < 8:
        raise ValueError("Invalid HD scenario payload")
    return data[:4] + struct.pack("<I", packed_at - 8) + data[8:]


def fixed_field(text, width):
    return text.encode("utf-8")[:width - 1].ljust(width, b"\0")


def convert_cpx2(data, name):
    scenarios = []
    for offset, size, title, filename in read_cpx2(data):
        scenario = normalize_scenario(data[offset:offset + size])
        scenarios.append((title, str(Path(filename).with_suffix(".scx")), scenario))
    out = bytearray(b"1.00" + fixed_field(name, 256) + struct.pack("<I", len(scenarios)))
    offset = 264 + 520 * len(scenarios)
    for title, filename, scenario in scenarios:
        out.extend(struct.pack("<II", len(scenario), offset))
        out.extend(fixed_field(title, 255))
        out.extend(fixed_field(filename, 257))
        offset += len(scenario)
    for _, _, scenario in scenarios:
        out.extend(scenario)
    return bytes(out)


def convert_folder(source, destination):
    source, destination = Path(source), Path(destination)
    if not source.is_dir():
        return
    destination.mkdir(parents=True, exist_ok=True)
    for path in sorted(source.rglob("*")):
        if not path.is_file():
            continue
        suffix = path.suffix.lower()
        if suffix == ".cpx2":
            content = convert_cpx2(path.read_bytes(), path.stem)
        elif suffix in (".cpx", ".cpn"):
            content = path.read_bytes()
            if content[:4] != b"1.00":
                raise ValueError("Unsupported campaign: " + path.name)
        else:
            continue
        target = destination / (path.stem + ".cpn")
        if target.exists():
            raise ValueError("Duplicate campaign name: " + path.stem)
        target.write_bytes(content)
