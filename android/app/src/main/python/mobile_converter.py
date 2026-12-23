"""Run the desktop HD extractors in an isolated, writable Android workspace."""
import json
import math
import os
import runpy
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


def run(work, source):
    scripts = os.path.join(work, "tools", "data")
    sys.path.insert(0, scripts)
    try:
        common = os.path.join(source, "resources", "_common")
        dat = os.path.join(common, "dat", "empires2_x1_p1.dat")
        strings = os.path.join(source, "resources", "en", "strings", "key-value", "key-value-strings-utf8.txt")
        for path in (dat, strings, os.path.join(common, "drs", "graphics")):
            if not os.path.exists(path):
                raise ValueError("Select the Age of Empires II HD folder containing resources.")
        os.environ["AOE_DAT_PATH"] = dat
        os.environ["AOE_DAT_GV"] = "TC"
        import datfile
        def load_dat():
            if datfile._cache is None:
                checkpoint("Reading game tables", 10)
                output = os.path.join(work, "dat.json")
                if Native.dump(dat, output) != 0:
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
        checkpoint("Converting HD archives", 15)
        old = sys.argv
        try:
            sys.argv = [hd.__file__, source]
            hd.main()
        finally:
            sys.argv = old
        prep.extract_palette()
        os.makedirs(os.path.join(prep.ASSETS, "extracted_data"), exist_ok=True)
        os.makedirs(os.path.join(prep.ASSETS, "sprites", "terrain"), exist_ok=True)
        for i, command in enumerate(prep.EXTRACTORS):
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
