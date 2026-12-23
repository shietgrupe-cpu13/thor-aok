import importlib.util
import os
import sys
import tempfile
import types
import unittest
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/data"))
import convert_hd as hd

class Native:
    @staticmethod
    def check(stage, percent):
        pass
    @staticmethod
    def quantize(source, palette, output):
        rgb = np.fromfile(source, dtype=np.uint8).reshape(-1, 3).astype(np.int32)
        pal = np.fromfile(palette, dtype=np.uint8).reshape(256, 3).astype(np.int32)
        result = []
        for chunk in np.array_split(rgb, 32):
            result.append(((chunk[:, None, :] - pal[None, :, :]) ** 2).sum(-1).argmin(1).astype(np.uint8))
        np.concatenate(result).tofile(output)
        return 0

class ConverterParity(unittest.TestCase):
    def test_classic_archive_patch_overrides_and_preserves_entries(self):
        java = types.ModuleType("java")
        java.jclass = lambda name: Native
        sys.modules["java"] = java
        spec = importlib.util.spec_from_file_location("mobile_converter",
                ROOT / "android/app/src/main/python/mobile_converter.py")
        mobile = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mobile)
        try:
            with tempfile.TemporaryDirectory() as tmp:
                base, patch, merged = [str(Path(tmp) / n) for n in ("base.drs", "patch.drs", "merged.drs")]
                hd.write_drs(base, {1: ("slp", b"base"), 2: ("wav", b"sound")})
                hd.write_drs(patch, {1: ("slp", b"updated"), 3: ("bina", b"new")})
                mobile.merge_drs([base, patch], merged)
                import slp
                blob, entries = slp.read_drs(merged)
                self.assertEqual({k: blob[o:o+n] for k, (o,n) in entries.items()},
                                 {1: b"updated", 2: b"sound", 3: b"new"})
        finally:
            sys.modules.pop("java", None)

    def test_terrain_matches_desktop(self):
        java = types.ModuleType("java")
        java.jclass = lambda name: Native
        sys.modules["java"] = java
        spec = importlib.util.spec_from_file_location("mobile_converter",
                ROOT / "android/app/src/main/python/mobile_converter.py")
        mobile = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mobile)
        with tempfile.TemporaryDirectory() as tmp:
            textures = Path(tmp) / "textures"
            textures.mkdir()
            rng = np.random.default_rng(17)
            Image.fromarray(rng.integers(0,256,(64,64,3),dtype=np.uint8)).save(textures / "grass_00_color.png")
            pal = [tuple(map(int, x)) for x in rng.integers(0,256,(256,3))]
            old_period, old_file = hd.PERIOD, hd.__file__
            try:
                hd.PERIOD = 1
                hd.__file__ = os.path.join(tmp, "tools", "data", "convert_hd.py")
                expected = hd.terrain(str(textures), {5: "grass"}, pal)
                actual = mobile.terrain(str(textures), {5: "grass"}, pal)
                self.assertEqual(expected, actual)
            finally:
                hd.PERIOD, hd.__file__ = old_period, old_file
                sys.modules.pop("java", None)

if __name__ == "__main__":
    unittest.main()
