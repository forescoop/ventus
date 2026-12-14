import importlib.util
import json
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location(
    "pinned_packages", Path(__file__).resolve().parent.parent / "pinned-packages.py"
)
pinned_packages = importlib.util.module_from_spec(spec)
spec.loader.exec_module(pinned_packages)


class PinsTests(unittest.TestCase):
    def test_only_own_packages(self):
        text = json.dumps({"pins": [
            {"identity": "ventus-core", "state": {"branch": "dev", "revision": "abc"}},
            {"identity": "ventus-windguru", "state": {"revision": "def"}},
            {"identity": "lottie-ios", "state": {"revision": "123"}},
        ]})
        self.assertEqual(pinned_packages.pins(text), {"ventus-core": "abc"})

    def test_merged_status(self):
        self.assertTrue(pinned_packages.merged("ahead"))
        self.assertTrue(pinned_packages.merged("identical"))
        self.assertFalse(pinned_packages.merged("diverged"))
        self.assertFalse(pinned_packages.merged("behind"))
        self.assertFalse(pinned_packages.merged(""))


if __name__ == "__main__":
    unittest.main()
