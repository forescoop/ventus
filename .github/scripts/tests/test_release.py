import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("release", SCRIPTS / "release.py")
release = importlib.util.module_from_spec(spec)
spec.loader.exec_module(release)


def resolved(pins):
    return json.dumps({"pins": [
        {"identity": name, "kind": "remoteSourceControl", "location": f"https://github.com/forescoop/{name}.git",
         "state": {"branch": "dev", "revision": sha}} for name, sha in pins.items()
    ], "version": 3}, indent=2).replace('": ', '" : ') + "\n"


class ReleaseTests(unittest.TestCase):
    def test_version_format(self):
        self.assertTrue(release.valid_version("1.2.0"))
        self.assertFalse(release.valid_version("1.2"))
        self.assertFalse(release.valid_version("v1.2.0"))

    def test_package_swift_pins_only_forescoop_packages(self):
        text = '.package(url: "https://github.com/forescoop/ventus-core.git", branch: "dev"),\n' \
               '.package(url: "https://github.com/firebase/firebase-ios-sdk.git", from: "12.0.0"),\n'
        out = release.pin_package_swift(text, "1.2.0")
        self.assertIn('ventus-core.git", exact: "1.2.0")', out)
        self.assertIn('from: "12.0.0"', out)

    def test_xcodegen_and_android(self):
        yml = "  VentusCore:\n    url: https://github.com/forescoop/ventus-core.git\n    branch: dev\n"
        self.assertIn("    exactVersion: 1.2.0", release.pin_xcodegen(yml, "1.2.0"))
        props = "ventus-core=dev\nventus-metno=abc\n"
        self.assertEqual(release.pin_android(props, "1.2.0"), "ventus-core=v1.2.0\nventus-metno=v1.2.0\n")

    def test_resolved_keeps_revision_and_sets_version(self):
        out = json.loads(release.pin_resolved(resolved({"ventus-core": "a" * 40, "firebase": "b" * 40}), "1.2.0"))
        states = {pin["identity"]: pin["state"] for pin in out["pins"]}
        self.assertEqual(states["ventus-core"], {"revision": "a" * 40, "version": "1.2.0"})
        self.assertEqual(states["firebase"]["branch"], "dev")

    def test_pins_must_agree_and_cover_every_package(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            all_pins = {name: "a" * 40 for name in release.PACKAGES}
            for name in release.RESOLVED_FILES:
                (root / name).parent.mkdir(parents=True, exist_ok=True)
            (root / release.ROOT_RESOLVED).write_text(resolved(all_pins))
            (root / release.STORE_RESOLVED).write_text(resolved({"ventus-core": "b" * 40}))
            pins, problems = release.release_pins(root)
            self.assertEqual(len(problems), 1)
            (root / release.STORE_RESOLVED).write_text(resolved({"ventus-core": "a" * 40}))
            pins, problems = release.release_pins(root)
            self.assertEqual(problems, [])
            self.assertEqual(set(pins), set(release.PACKAGES))


if __name__ == "__main__":
    unittest.main()
