#!/usr/bin/env python3
"""Holds back anything new that could smuggle something into the app, until it has been approved.

  approval.py source           compares SmartTube's build files and ready-made programs, before any of them runs
  approval.py app <apk>...     compares the finished app's permissions and native libraries
  approval.py ... --write      approves what's there now

What is approved sits in .github/flex/approved. Prints what's new and exits with 3 if there is anything.
Things that went away are fine.
"""
import hashlib
import os
import re
import subprocess
import sys
import zipfile

ROOT = subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True, text=True, check=True).stdout.strip()
APPROVED = os.path.join(ROOT, ".github/flex/approved")

# Files that decide what a build does
BUILD_FILE = re.compile(r"(^|/)(gradle/.*|buildSrc/.*|gradlew(\.bat)?|gradle\.properties|local\.properties|\.gitmodules"
                        r"|[^/]*\.gradle(\.kts)?|[^/]*\.versions\.toml)$")
# Ready-made programs, whatever they're called: Linux, Android, Java, Windows and archives such as jar, aar and apk
PROGRAM = (b"\x7fELF", b"dex\n", b"\xca\xfe\xba\xbe", b"MZ", b"PK\x03\x04", b"!<arch>\n")
# SmartTube raises these with every release
VERSION_LINE = re.compile(rb'^[ \t]*(versionCode \d+|versionName "[\w. -]+")[ \t]*\r?$', re.M)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def tracked(folder):
    """Every file git knows, submodules included. Yields (path, mode)."""
    out = subprocess.run(["git", "-C", folder, "ls-files", "-s", "-z"], capture_output=True, check=True).stdout
    for entry in out.decode("utf-8", "surrogateescape").split("\0"):
        if not entry:
            continue
        info, name = entry.split("\t", 1)
        mode = info.split(" ")[0]
        path = os.path.join(folder, name)
        if mode == "160000":  # a submodule
            if not os.path.exists(os.path.join(path, ".git")):
                sys.exit(f"The submodule {name} is missing")
            yield from tracked(path)
        else:
            yield path, mode


def source():
    found = {}
    for path, mode in tracked(ROOT):
        name = os.path.relpath(path, ROOT)
        if name.startswith(".github/"):  # Flex's own, a SmartTube update can't change it
            continue
        if mode == "120000":
            found[f"link {name}"] = digest(os.fsencode(os.readlink(path)))
            continue
        with open(path, "rb") as file:
            data = file.read()
        if BUILD_FILE.search(name):
            if name == "smarttubetv/build.gradle":
                data = VERSION_LINE.sub(b"", data)
            found[f"build file {name}"] = digest(data)
        elif data.startswith(PROGRAM):
            found[f"program {name}"] = digest(data)
    return found


def app(apks):
    tools = os.path.join(os.environ["ANDROID_HOME"], "build-tools")
    aapt = os.path.join(tools, max(os.listdir(tools), key=lambda v: [int(n) for n in re.findall(r"\d+", v)]), "aapt2")
    found = {}
    for apk in apks:
        badging = subprocess.run([aapt, "dump", "badging", apk], capture_output=True, text=True, check=True).stdout
        for name in re.findall(r"^uses-permission[^:]*: name='([^']+)'", badging, re.M):
            found[f"permission {name}"] = "-"
        with zipfile.ZipFile(apk) as file:
            for entry in file.infolist():
                data = file.read(entry)
                if re.fullmatch(r"classes\d*\.dex", entry.filename):
                    continue
                if entry.filename.startswith("lib/") or data.startswith(PROGRAM):
                    found[f"library {entry.filename}"] = digest(data)
    return found


def main():
    args = [arg for arg in sys.argv[1:] if arg != "--write"]
    kind = args[0]
    found = source() if kind == "source" else app(args[1:])
    if not found:
        sys.exit("Found nothing at all, so something is wrong with this check")
    path = os.path.join(APPROVED, f"{kind}.txt")
    if "--write" in sys.argv:
        os.makedirs(APPROVED, exist_ok=True)
        with open(path, "w", encoding="utf-8", errors="surrogateescape") as file:
            file.writelines(f"{value} {name}\n" for name, value in sorted(found.items()))
        return
    approved = {}
    with open(path, encoding="utf-8", errors="surrogateescape") as file:
        for line in file:
            value, name = line.rstrip("\n").split(" ", 1)
            approved[name] = value
    new = [f"{'Changed' if name in approved else 'New'} {name}" for name, value in sorted(found.items())
           if approved.get(name) != value]
    for line in new[:60]:
        # Names come from SmartTube, so nothing in them may turn into formatting or a mention
        print("- `" + re.sub(r"[^\w ./$+-]", "?", line) + "`")
    if len(new) > 60:
        print(f"- and {len(new) - 60} more")
    sys.exit(3 if new else 0)


main()
