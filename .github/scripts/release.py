import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

OWNER = "forescoop"
PACKAGES = ["ventus-core", "ventus-openmeteo", "ventus-metno", "ventus-accuweather", "ventus-weatherkit", "ventus-pirateweather", "ventus-stormglass", "ventus-windguru"]
ROOT_RESOLVED = "Package.resolved"
STORE_RESOLVED = "App/Ventus.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved"
DEV_RESOLVED = "App/VentusDev/VentusDev.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved"
RESOLVED_FILES = [ROOT_RESOLVED, STORE_RESOLVED, DEV_RESOLVED]
XCODEGEN_FILES = ["App/xcodegen/common.yml", "App/VentusDev/project.yml"]
ANDROID_PINS = "Android/dependencies.properties"


def valid_version(version):
    return re.fullmatch(r"\d+\.\d+\.\d+", version) is not None


def resolved_pins(path):
    if not path.exists():
        return {}
    data = json.loads(path.read_text())
    return {
        pin["identity"]: pin["state"]["revision"]
        for pin in data.get("pins", [])
        if pin["identity"] in PACKAGES
    }


def release_pins(root):
    pins = {}
    problems = []
    for name in RESOLVED_FILES:
        for repo, revision in resolved_pins(root / name).items():
            if repo in pins and pins[repo] != revision:
                problems.append(f"{repo} is pinned to {pins[repo][:7]} and {revision[:7]} ({name})")
            pins.setdefault(repo, revision)
    missing = [repo for repo in PACKAGES if repo not in pins]
    if missing:
        problems.append("No pin for " + ", ".join(missing))
    return pins, problems


def pin_resolved(text, version):
    data = json.loads(text)
    for pin in data.get("pins", []):
        if pin["identity"] in PACKAGES:
            pin["state"] = {"revision": pin["state"]["revision"], "version": version}
    return json.dumps(data, indent=2, ensure_ascii=False).replace('": ', '" : ') + "\n"


def pin_package_swift(text, version):
    pattern = r'(\.package\(url: "https://github\.com/' + OWNER + r'/ventus-[\w-]+\.git", )branch: "dev"\)'
    return re.sub(pattern, lambda m: f'{m.group(1)}exact: "{version}")', text)


def pin_xcodegen(text, version):
    pattern = r"(url: https://github\.com/" + OWNER + r"/ventus-[\w-]+\.git\n(\s+))branch: dev"
    return re.sub(pattern, lambda m: f"{m.group(1)}exactVersion: {version}", text)


def pin_android(text, version):
    return re.sub(r"^(ventus-[\w-]+)=.*$", lambda m: f"{m.group(1)}=v{version}", text, flags=re.M)


def rewrite(root, version):
    changed = []
    edits = [(name, pin_resolved) for name in RESOLVED_FILES]
    edits += [("Package.swift", pin_package_swift)]
    edits += [(name, pin_xcodegen) for name in XCODEGEN_FILES]
    edits += [(ANDROID_PINS, pin_android)]
    for name, edit in edits:
        path = root / name
        if not path.exists():
            continue
        before = path.read_text()
        after = edit(before, version)
        if after != before:
            path.write_text(after)
            changed.append(name)
    return changed


def gh(*args):
    result = subprocess.run(["gh", *args], capture_output=True, text=True)
    return result.returncode, result.stdout.strip(), result.stderr.strip()


def existing_tag(repo, tag):
    code, out, _ = gh("api", f"repos/{OWNER}/{repo}/git/ref/tags/{tag}", "--jq", ".object.sha")
    return out if code == 0 else None


def create_tag(repo, tag, sha):
    code, _, err = gh("api", f"repos/{OWNER}/{repo}/git/refs", "-f", f"ref=refs/tags/{tag}", "-f", f"sha={sha}")
    if code != 0:
        raise SystemExit(f"Could not tag {repo}: {err}")


def main(argv=None):
    parser = argparse.ArgumentParser()
    parser.add_argument("version")
    parser.add_argument("--root", default=".")
    parser.add_argument("--tag", action="store_true")
    args = parser.parse_args(argv)
    if not valid_version(args.version):
        raise SystemExit(f"Version must look like 1.2.0, got {args.version}")
    root = Path(args.root)
    tag = f"v{args.version}"
    pins, problems = release_pins(root)
    if problems:
        raise SystemExit("\n".join(problems))
    for repo in PACKAGES:
        sha = pins[repo]
        current = existing_tag(repo, tag)
        if current and current != sha:
            raise SystemExit(f"{repo} already has {tag} at {current[:7]}, not {sha[:7]}")
        state = "already tagged" if current else ("tagging" if args.tag else "would tag")
        print(f"{repo}: {state} {tag} at {sha[:7]}")
        if args.tag and not current:
            create_tag(repo, tag, sha)
    changed = rewrite(root, args.version)
    for name in changed:
        print(f"pinned {name} to {tag}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
