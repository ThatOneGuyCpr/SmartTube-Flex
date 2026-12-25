"""Writes flex.json, the file the TV app reads to find updates, and the release notes."""
import json
import os
import subprocess
import sys

apk_dir, version, code, tag = sys.argv[1:5]
base = f"https://github.com/{os.environ['GITHUB_REPOSITORY']}/releases/download/{tag}/"


def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True).stdout.strip()


last = git("describe", "--tags", "--abbrev=0", "--match", "v*-flex.*")
messages = git("log", "--format=%B", f"{last}..HEAD" if last else "-1")
changes = [line.strip().removeprefix("- ") for line in messages.splitlines() if line.strip()]
changes = list(dict.fromkeys(changes))[:15] or ["Small fixes"]

apks = {}
for name in sorted(os.listdir(apk_dir)):
    if name.endswith(".apk"):
        apks[name[:-4].rsplit(f"{version}_", 1)[1]] = name
package = {"downloadUrl": base + apks["universal"], "downloadUrlList": [base + apks["universal"]]}
for abi, name in apks.items():
    if abi != "universal":
        package[f"downloadUrlList_{abi}"] = [base + name, base + apks["universal"]]

with open("flex.json", "w", encoding="utf-8") as f:
    json.dump({"package": package, version: {"versionCode": int(code), "changelog": changes}},
              f, indent=2, ensure_ascii=False)
with open("notes.md", "w", encoding="utf-8") as f:
    f.write("\n".join(f"- {c}" for c in changes) + "\n\n")
    f.write(f"For a first install, use `{apks['universal']}`. After that the app updates itself.\n")
