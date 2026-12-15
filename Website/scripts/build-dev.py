import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PUBLIC = ROOT / "public"
OUTPUT = ROOT / "dev-public"
BANNER = '<p class="dev-banner" role="note">Development site · <a href="https://ventus.ar/">ventus.ar</a></p>'
STYLE = """
.dev-banner { position: sticky; top: 0; z-index: 100; margin: 0; padding: .45rem 1rem; background: #f2b134; color: #1b1300; font-size: .85rem; font-weight: 800; text-align: center; }
.dev-banner a { color: inherit; }
"""
LIVE_ONLY = re.compile(r'\s*<(\w+) class="live-only">.*?</\1>', re.S)
ROBOTS = "User-agent: *\nDisallow: /\n"


def build(source=PUBLIC, output=OUTPUT):
    if output.exists():
        shutil.rmtree(output)
    shutil.copytree(source, output, ignore=shutil.ignore_patterns(".well-known"))
    for page in output.rglob("*.html"):
        text = page.read_text()
        if "<body>" not in text:
            sys.exit(f"{page.relative_to(output)} has no <body> tag")
        text = LIVE_ONLY.sub("", text).replace(' class="dev-only" hidden>', ' class="dev-only">')
        page.write_text(text.replace("<body>", "<body>\n    " + BANNER, 1))
    styles = output / "styles.css"
    styles.write_text(styles.read_text() + STYLE)
    (output / "robots.txt").write_text(ROBOTS)
    return output


if __name__ == "__main__":
    if len(sys.argv) == 3:
        print(f"Built {build(Path(sys.argv[1]), Path(sys.argv[2]))}")
    else:
        print(f"Built {build().relative_to(ROOT)}")
