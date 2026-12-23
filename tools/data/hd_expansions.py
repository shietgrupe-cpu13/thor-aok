"""Portable handling of optional HD expansion files supplied by the player.

The original archives remain the base. Expansion members overlay their matching
resource IDs. No commercial data is included in the source distribution.
"""
import os
import re
import shutil
import struct
from pathlib import Path

import convert_hd as hd


def overlay_archive(archive, replacements):
    """Replace numbered members without loading the entire archive into RAM."""
    if not replacements:
        return
    archive = Path(archive)
    with archive.open("rb") as src:
        header = src.read(64)
        if len(header) != 64:
            raise ValueError("Invalid DRS header")
        count = struct.unpack_from("<I", header, 56)[0]
        if count > 256:
            raise ValueError("Invalid DRS table count")
        tables = src.read(12 * count)
        entries = {}
        size = archive.stat().st_size
        for kind, at, n in struct.iter_unpack("<4sII", tables):
            if at + n * 12 > size:
                raise ValueError("Invalid DRS table")
            src.seek(at)
            for fid, offset, length in struct.iter_unpack("<III", src.read(n * 12)):
                if offset + length > size:
                    raise ValueError("Invalid DRS member")
                entries[fid] = (kind, archive, offset, length)
    for fid, path in replacements.items():
        path = Path(path)
        entries[fid] = (hd.TYPES[path.suffix[1:].lower()], path, 0, path.stat().st_size)
    groups = {}
    for fid, (kind, *_rest) in sorted(entries.items()):
        groups.setdefault(kind, []).append(fid)
    table_at = 64 + 12 * len(groups)
    data_at = table_at + 12 * len(entries)
    temp = archive.with_suffix(".tmp")
    try:
        with temp.open("wb") as out:
            out.write(header[:56] + struct.pack("<II", len(groups), data_at))
            pos = table_at
            for kind, ids in groups.items():
                out.write(struct.pack("<4sII", kind, pos, len(ids)))
                pos += 12 * len(ids)
            pos = data_at
            for ids in groups.values():
                for fid in ids:
                    length = entries[fid][3]
                    out.write(struct.pack("<III", fid, pos, length))
                    pos += length
            for ids in groups.values():
                for fid in ids:
                    _, path, offset, length = entries[fid]
                    with path.open("rb") as src:
                        src.seek(offset)
                        while length:
                            block = src.read(min(length, 1024 * 1024))
                            if not block:
                                raise ValueError("Truncated DRS member")
                            out.write(block)
                            length -= len(block)
        os.replace(temp, archive)
    finally:
        if temp.exists():
            temp.unlink()


def script_key(name):
    return "".join(c.lower() for c in name if c.isascii() and c.isalnum())


def add_scripts(files, expansion, extra_maps=None):
    """Extend the archive index, preserving the existing script IDs."""
    listing, base = files[hd.RANDOM_MAP_DEF][1].split(b"*/", 1)
    ids = {script_key(n.decode("latin1")): int(i)
           for n, i in re.findall(rb"(\w+)\.rms\s+(\d+)", listing)}
    map_ids = dict(ids)
    # The expansion definition includes additional terrain and object constants.
    definition = Path(expansion) / "random_map.def"
    if definition.is_file():
        base = definition.read_bytes()
    next_id = max(70000, max(files, default=0) + 1)
    names = {}
    for folder in (Path(expansion), Path(extra_maps) if extra_maps else None):
        if folder is None or not folder.is_dir():
            continue
        for path in sorted(folder.iterdir()):
            ext = path.suffix.lower()
            if not path.is_file() or ext not in (".rms", ".inc"):
                continue
            key = script_key(path.stem)
            if not key or key == "randommap":
                continue
            if key not in names:
                names[key] = (path, ext)
    for key, (path, ext) in sorted(names.items()):
        if key not in ids:
            while next_id in files:
                next_id += 1
            ids[key] = next_id
            next_id += 1
        fid = ids[key]
        data = path.read_bytes()
        if ext == ".rms":
            map_ids[key] = fid
            data = b"#include_drs random_map.def %d\r\n" % hd.RANDOM_MAP_DEF + data
        files[fid] = ("rms", data)
    # Resolve include IDs by filename after allocating every member.
    def include(match):
        name = match.group(1)
        key = script_key(Path(name.decode("latin1")).stem)
        return (b"#include_drs " + name + b" " + str(ids[key]).encode()
                if key in ids else match.group(0))
    for key in names:
        fid = ids[key]
        kind, data = files[fid]
        files[fid] = (kind, re.sub(rb"#include_drs\s+(\S+)\s+\d+", include, data))
    lines = ["%s.rms %d" % (key, fid) for key, fid in sorted(map_ids.items())]
    files[hd.RANDOM_MAP_DEF] = ("rms", ("/* " + "\n".join(lines) + " */\n").encode() + base)
    # The expansion's Petersen scripts use the same logical names as the base.
    for i, name in enumerate(hd.AI_FILES):
        for filename in ("elite " + name + ".per2", name + ".per2"):
            path = Path(expansion) / filename
            if path.is_file():
                files[hd.FIRST_AI + i] = ("per", path.read_bytes().replace(b'"elite ', b'"'))
                break


def convert(work, source):
    common = Path(source) / "resources" / "_common"
    expansion = common / "drs" / "gamedata_x2"
    if not expansion.is_dir():
        return
    data = Path(work) / "assets" / "original" / "Data"
    overlays = {"graphics.drs": {}, "interfac.drs": {}, "sounds.drs": {}}
    for path in sorted(expansion.iterdir()):
        if not path.is_file() or not path.stem.isdigit():
            continue
        ext = path.suffix.lower()
        if ext == ".slp":
            target = "interfac.drs" if int(path.stem) >= 50000 else "graphics.drs"
        elif ext == ".wav":
            target = "sounds.drs"
        else:
            continue
        overlays[target][int(path.stem)] = path
    for archive, entries in overlays.items():
        overlay_archive(data / archive, entries)
    # Rebuild the script archive from the base so IDs and includes stay coherent.
    files = hd.gamedata(str(common / "drs" / "gamedata_x1"))
    add_scripts(files, expansion, common / "random-map-scripts")
    hd.write_drs(data / "gamedata.drs", files)
    ai = common / "ai"
    if ai.is_dir():
        shutil.copytree(ai, Path(work) / "assets" / "original" / "AI",
                        dirs_exist_ok=True, copy_function=shutil.copyfile)

    import hd_campaigns
    hd_campaigns.convert_folder(common / "drs" / "retail-campaigns",
                                Path(work) / "assets" / "original" / "Campaign")
