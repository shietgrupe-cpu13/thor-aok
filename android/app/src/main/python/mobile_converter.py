"""Run the desktop HD extractors in an isolated, writable Android workspace."""
import json
import math
import os
import runpy
import shutil
import struct
import sys

from java import jclass
Native = jclass("org.openaok.game.ConverterNative")


def checkpoint(stage, percent):
    Native.check(stage, percent)


def terrain(textures, dat_terrains, pal):
    from PIL import Image
    import convert_hd as hd
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(hd.__file__))))
    rgbfile = os.path.join(root, "texture.rgb")
    palfile = os.path.join(root, "palette.bin")
    idxfile = os.path.join(root, "texture.idx")
    with open(palfile, "wb") as f:
        f.write(bytes(c for color in pal for c in color))
    side = int(hd.PERIOD * 48.5)
    rows = hd.diamond()
    found = {n.lower().split("_00_")[0]: n for n in os.listdir(textures)}
    files = {}
    for index, (slp_id, name) in enumerate(sorted(dat_terrains.items())):
        checkpoint("Converting terrain", 20 + 35 * index // max(1, len(dat_terrains)))
        if name.lower() not in found:
            continue
        with Image.open(os.path.join(textures, found[name.lower()])) as image:
            rgb = image.convert("RGB").resize((side, side), Image.Resampling.LANCZOS)
            with open(rgbfile, "wb") as f:
                f.write(rgb.tobytes())
        if Native.quantize(rgbfile, palfile, idxfile) != 0:
            raise RuntimeError("Terrain palette conversion failed")
        with open(idxfile, "rb") as f:
            pixels = f.read()
        if len(pixels) != side * side:
            raise RuntimeError("Incomplete terrain texture")
        frames = []
        for column in range(hd.PERIOD):
            for row in range(hd.PERIOD):
                tile_y = (hd.PERIOD - row) % hd.PERIOD
                frame = []
                for y, (left, width) in enumerate(rows):
                    values = bytearray()
                    py = y + .5
                    for x in range(left, left + width):
                        px = x + .5 - hd.TILE_W / 2
                        u = column + (px / 48.5 + py / 24.5) / 2
                        v = tile_y + (py / 24.5 - px / 48.5) / 2
                        tx = math.floor(u / hd.PERIOD * side) % side
                        ty = math.floor(v / hd.PERIOD * side) % side
                        values.append(pixels[ty * side + tx])
                    frame.append(values)
                frames.append(frame)
        files[slp_id] = ("slp", hd.encode_slp(frames))
    return files


def merge_drs(paths, destination):
    """Merge a classic archive and its expansion patch, retaining table types."""
    entries = {}
    for path in paths:
        with open(path, "rb") as f:
            blob = f.read()
        count = struct.unpack_from("<I", blob, 56)[0]
        for table in range(count):
            kind, offset, size = struct.unpack_from("<4sII", blob, 64 + table * 12)
            for index in range(size):
                fid, start, length = struct.unpack_from("<III", blob, offset + index * 12)
                entries[fid] = (kind, blob[start:start + length])
    tables = {}
    for fid, (kind, data) in sorted(entries.items()):
        tables.setdefault(kind, []).append((fid, data))
    table_at = 64 + 12 * len(tables)
    data_at = table_at + 12 * len(entries)
    with open(destination, "wb") as f:
        f.write(b"Copyright (c) 1997 Ensemble Studios.\x1a\0\0\0"[:40].ljust(40, b"\0"))
        f.write(b"1.00" + b"tribe".ljust(12, b"\0"))
        f.write(struct.pack("<II", len(tables), data_at))
        for kind, group in tables.items():
            f.write(struct.pack("<4sII", kind, table_at, len(group)))
            table_at += len(group) * 12
        for group in tables.values():
            for fid, data in group:
                f.write(struct.pack("<III", fid, data_at, len(data)))
                data_at += len(data)
        for group in tables.values():
            for _, data in group:
                f.write(data)


def classic_archives(work, source, prep):
    data = os.path.join(source, "Data")
    out = os.path.join(work, "assets", "original", "Data")
    os.makedirs(out, exist_ok=True)
    for src, dst in (("graphics.drs", "graphics.drs"), ("interfac.drs", "interfac.drs"),
                     ("terrain.drs", "terrain.drs"), ("blendomatic_x1.dat", "blendomatic.dat"),
                     ("BlkEdge.Dat", "BlkEdge.Dat"), ("TileEdge.Dat", "TileEdge.Dat")):
        checkpoint("Preparing classic archives", 15)
        shutil.copyfile(os.path.join(data, src), os.path.join(out, dst))
    for base, patch, dst in (("gamedata_x1.drs", "gamedata_x1_p1.drs", "gamedata.drs"),
                             ("sounds.drs", "sounds_x1.drs", "sounds.drs")):
        paths = [os.path.join(data, base)]
        if os.path.isfile(os.path.join(data, patch)):
            paths.append(os.path.join(data, patch))
        merge_drs(paths, os.path.join(out, dst))
    fonts = os.path.join(work, "original_game_1999", "SYSTEM", "FONTS")
    os.makedirs(fonts, exist_ok=True)
    for name in os.listdir(os.path.join(data, "fonts")):
        shutil.copyfile(os.path.join(data, "fonts", name), os.path.join(fonts, name.upper()))
    original = os.path.join(work, "assets", "original")
    for src, dst in (("Campaign", "Campaign"), ("Sound/campaign", "Sound/campaign")):
        path = os.path.join(source, src)
        if os.path.isdir(path):
            shutil.copytree(path, os.path.join(original, dst), copy_function=shutil.copyfile,
                            dirs_exist_ok=True)
    stream = os.path.join(work, "original_game_1999", "GAME", "SOUND", "STREAM")
    for src in ("Sound/stream", "Sound/music"):
        folder = os.path.join(source, src)
        if not os.path.isdir(folder):
            continue
        os.makedirs(stream, exist_ok=True)
        for name in os.listdir(folder):
            target = name.upper()
            if src == "Sound/music" and target.startswith("XMUSIC") and target.endswith(".MP3"):
                try:
                    target = "MUSIC%d.MP3" % (int(target[6:-4]) + 1)
                except ValueError:
                    continue
            elif src == "Sound/music":
                continue
            path = os.path.join(folder, name)
            if os.path.isfile(path):
                shutil.copyfile(path, os.path.join(stream, target))


def classic_language(source, prep):
    import extract_language
    os.makedirs(os.path.dirname(extract_language.OUT), exist_ok=True)
    strings = {}
    for name in ("language.dll", "language_x1.dll", "language_x1_p1.dll"):
        path = os.path.join(source, "Bin", "en", name)
        if os.path.isfile(path):
            strings.update(extract_language.extract(path))
    if not strings:
        raise ValueError("English language DLLs are missing.")
    with open(extract_language.OUT, "w", encoding="utf-8") as f:
        json.dump({str(k): v for k, v in sorted(strings.items())}, f,
                  ensure_ascii=False, separators=(",", ":"), sort_keys=True)


def run(work, source, classic=False):
    scripts = os.path.join(work, "tools", "data")
    sys.path.insert(0, scripts)
    try:
        common = os.path.join(source, "resources", "_common")
        dat = (os.path.join(source, "Data", "empires2_x1_p1.dat") if classic
               else os.path.join(common, "dat", "empires2_x1_p1.dat"))
        expansion = os.path.join(common, "dat", "empires2_x2_p1.dat")
        version = "TC"
        if not classic and os.path.isfile(expansion):
            dat, version = expansion, "Cysion"
        strings = os.path.join(source, "resources", "en", "strings", "key-value", "key-value-strings-utf8.txt")
        required = (dat,) if classic else (dat, strings, os.path.join(common, "drs", "graphics"))
        for path in required:
            if not os.path.exists(path):
                raise ValueError("Select the Age of Empires II HD folder containing resources.")
        os.environ["AOE_DAT_PATH"] = dat
        os.environ["AOE_DAT_GV"] = version
        import datfile
        def load_dat():
            if datfile._cache is None:
                checkpoint("Reading game tables", 10)
                output = os.path.join(work, "dat.json")
                if Native.dump(dat, output, version) != 0:
                    raise ValueError("Could not read the HD game data file.")
                with open(output, encoding="utf-8") as f:
                    datfile._cache = json.load(f)
                os.remove(output)
            return datfile._cache
        datfile.load = load_dat
        import prepare_data as prep
        import convert_hd as hd
        hd.terrain = terrain
        os.makedirs(prep.ASSETS, exist_ok=True)
        if classic:
            classic_archives(work, source, prep)
            classic_language(source, prep)
        else:
            checkpoint("Converting HD archives", 15)
            old = sys.argv
            try:
                sys.argv = [hd.__file__, source]
                hd.main()
                if version == "Cysion":
                    import hd_expansions
                    checkpoint("Merging HD expansion archives", 40)
                    hd_expansions.convert(work, source)
            finally:
                sys.argv = old
        prep.extract_palette()
        os.makedirs(os.path.join(prep.ASSETS, "extracted_data"), exist_ok=True)
        os.makedirs(os.path.join(prep.ASSETS, "sprites", "terrain"), exist_ok=True)
        for i, command in enumerate(prep.EXTRACTORS):
            if classic and command[0] == "extract_language.py":
                continue
            checkpoint("Extracting " + command[0], 55 + 30 * i // len(prep.EXTRACTORS))
            args = list(command[1:])
            if command[0] == "extract_language.py":
                args.append(strings)
            old = sys.argv
            try:
                path = os.path.join(scripts, command[0])
                sys.argv = [path] + args
                runpy.run_path(path, run_name="__main__")
            finally:
                sys.argv = old
        import package_data
        # The platform font supplies the Arial-metric fallback when available.
        package_data.ARIAL = [("/system/fonts/Roboto-Regular.ttf", "/system/fonts/Roboto-Bold.ttf")]
        packer = package_data.Packer()
        copy = packer.copy
        def checked_copy(src, dst):
            checkpoint("Packaging converted data", 90)
            copy(src, dst)
        packer.copy = checked_copy
        checkpoint("Packaging converted data", 90)
        packer.lay_out(os.path.join(work, "OpenAoK-data"))
        checkpoint("Validating manifest", 98)
        return os.path.join(work, "OpenAoK-data")
    finally:
        sys.path.remove(scripts)
        for name in ("datfile", "prepare_data", "convert_hd", "gamedata", "slp", "package_data"):
            sys.modules.pop(name, None)
