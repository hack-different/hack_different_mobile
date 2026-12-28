"""Offline checks for the public directory. No credentials or memberships are needed."""
from pathlib import Path
import runpy
import unittest

cli = runpy.run_path(str(Path(__file__).with_name("tribes")))
audit, resolve = cli["audit"], cli["resolve"]


class DirectoryTest(unittest.TestCase):
    def setUp(self):
        self.state = dict(tags=[("Retro", "t")], roles=[dict(name="Retro", id="r")],
                          channels=[dict(name="retro", id="c")])
        self.row = resolve(self.state, "Retro", "retro")

    def test_links_all_three_objects(self):
        audit([self.row], self.state)
        self.assertEqual(self.row, dict(name="Retro", tribeId="t", roleId="r", channel="retro", channelId="c"))

    def test_rejects_id_drift(self):
        for key in ("roleId", "channelId", "tribeId"):
            with self.subTest(key=key), self.assertRaisesRegex(SystemExit, "Stale"):
                audit([{**self.row, key: "other"}], self.state)

    def test_rejects_duplicates(self):
        with self.assertRaisesRegex(SystemExit, "Duplicate"):
            audit([self.row, self.row], self.state)

    def test_rejects_missing_or_ambiguous_matches(self):
        for key in ("tags", "roles", "channels"):
            for count in (0, 2):
                with self.subTest(key=key, count=count), self.assertRaises(SystemExit):
                    audit([self.row], {**self.state, key: self.state[key] * count})


if __name__ == "__main__":
    unittest.main()
