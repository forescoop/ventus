import argparse
import json
import subprocess
import sys

RESOLVED = [
    "Package.resolved",
    "App/Ventus.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved",
]
PACKAGES = {"ventus-core", "ventus-openmeteo", "ventus-metno", "ventus-accuweather", "ventus-weatherkit", "ventus-pirateweather", "ventus-stormglass"}
BRANCHES = ["dev", "master"]


def pins(text):
    return {
        pin["identity"]: pin["state"]["revision"]
        for pin in json.loads(text).get("pins", [])
        if pin["identity"] in PACKAGES and pin.get("state", {}).get("revision")
    }


def merged(status):
    return status in ("ahead", "identical")


def compare(repo, sha, branch):
    out = subprocess.run(
        ["gh", "api", f"repos/{repo}/compare/{sha}...{branch}", "--jq", ".status"],
        capture_output=True,
        text=True,
    )
    return out.stdout.strip() if out.returncode == 0 else ""


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--owner", default="forescoop")
    args = parser.parse_args()
    failures = []
    seen = {}
    for path in RESOLVED:
        with open(path) as f:
            for name, sha in pins(f.read()).items():
                seen.setdefault((name, sha), []).append(path)
    for (name, sha), paths in sorted(seen.items()):
        repo = f"{args.owner}/{name}"
        if any(merged(compare(repo, sha, b)) for b in BRANCHES):
            print(f"ok {name} {sha[:7]}")
            continue
        failures.append(name)
        print(
            f"::error title={name} not merged::{name} is pinned to {sha[:7]} in {', '.join(paths)}, "
            f"which is not in {repo} dev. Merge the {name} PR first, then pin its dev commit."
        )
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
