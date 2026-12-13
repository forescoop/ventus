import importlib.util
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent.parent / "build-dev.py"
spec = importlib.util.spec_from_file_location("build_dev", SCRIPT)
build_dev = importlib.util.module_from_spec(spec)
spec.loader.exec_module(build_dev)


class BuildDevTests(unittest.TestCase):
    def test_the_real_site_builds_as_a_development_copy(self):
        with tempfile.TemporaryDirectory() as folder:
            output = build_dev.build(output=Path(folder) / "dev-public")
            pages = list(output.rglob("*.html"))
            self.assertTrue(pages)
            for page in pages:
                self.assertEqual(page.read_text().count('class="dev-banner"'), 1, page)
            self.assertFalse((output / ".well-known").exists())
            self.assertEqual((output / "robots.txt").read_text(), "User-agent: *\nDisallow: /\n")
            self.assertIn(".dev-banner", (output / "styles.css").read_text())
            self.assertNotIn("dev-banner", (build_dev.PUBLIC / "index.html").read_text())

    def test_dev_shows_dev_only_and_drops_live_only(self):
        with tempfile.TemporaryDirectory() as folder:
            output = build_dev.build(output=Path(folder) / "dev-public")
            for page in output.rglob("whats-new/index.html"):
                text = page.read_text()
                self.assertNotIn("live-only", text, page)
                self.assertIn('class="dev-only">', text, page)
                self.assertNotIn(" hidden>", text, page)


if __name__ == "__main__":
    unittest.main()
