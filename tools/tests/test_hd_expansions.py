import struct
import sys
import tempfile
import unittest
import zlib
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "data"))
import convert_hd as hd
import hd_campaigns as campaigns
import hd_expansions as expansions


def scenario():
    header = (b"1.21" + struct.pack("<I", 0) + struct.pack("<III", 3, 0, 1)
              + b"\0" + struct.pack("<II", 0, 8) + bytes(24))
    compressor = zlib.compressobj(wbits=-15)
    return header + compressor.compress(b"scenario payload") + compressor.flush()


def cpx2():
    sc = scenario()
    name = b"test.scx2"
    field = struct.pack("<HH", len(name), 0) + name
    start = 12 + 4 + 8 + len(field) * 2
    return (b"2.00" + bytes(8) + struct.pack("<III", 1, len(sc), start)
            + field + field + sc)


class ExpansionTests(unittest.TestCase):
    def test_campaign_table_and_header(self):
        original = cpx2()
        output = campaigns.convert_cpx2(original, "test")
        self.assertEqual(output[:4], b"1.00")
        count, size, offset = struct.unpack_from("<III", output, 260)
        self.assertEqual(count, 1)
        self.assertEqual(offset, 784)
        self.assertEqual(size, len(scenario()))
        self.assertEqual(struct.unpack_from("<I", output, offset + 4)[0], 45)
        with self.assertRaises(ValueError):
            campaigns.convert_cpx2(original[:-3], "test")

    def test_archive_overlay_keeps_other_members(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            archive = root / "graphics.drs"
            hd.write_drs(archive, {1: ("slp", b"old"), 2: ("wav", b"audio")})
            replacement = root / "1.slp"
            replacement.write_bytes(b"updated")
            expansions.overlay_archive(archive, {1: replacement})
            data = archive.read_bytes()
            count = struct.unpack_from("<I", data, 56)[0]
            members = {}
            for i in range(count):
                kind, at, n = struct.unpack_from("<4sII", data, 64 + 12 * i)
                for j in range(n):
                    fid, start, length = struct.unpack_from("<III", data, at + 12 * j)
                    members[fid] = (kind, data[start:start + length])
            self.assertEqual(members[1][1], b"updated")
            self.assertEqual(members[2][1], b"audio")

    def test_script_keys_preserve_versions(self):
        self.assertNotEqual(expansions.script_key("es_test_v1"),
                            expansions.script_key("es_test_v2"))


if __name__ == "__main__":
    unittest.main()
