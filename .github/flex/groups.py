#!/usr/bin/env python3
"""Splits tests into groups that take about as long as each other. Every group gets its own emulator.

  groups.py                  all of them
  groups.py update           the ones for a SmartTube update that nobody is watching
  groups.py <name> <name>…   just these

Prints a JSON list for a workflow's matrix, such as ["dayNight", "pages playing"].
"""
import json
import sys

# How many seconds each takes, roughly
TESTS = {
    "screens": 82, "menuEdits": 51, "extras": 57, "player": 61, "playing": 45, "pages": 150, "update": 67,
    "scrolling": 33, "regressions": 18, "dayNight": 195, "importBackup": 50, "savers": 130, "panels": 110, "settings": 90, "blanks": 75, "fastMenu": 45, "rearrange": 70, "time": 80, "clean": 100,
}
# These need YouTube to answer quickly, or a video from the web. A slow evening shouldn't hold up a good update.
NEEDS_WEB = {"playing", "pages"}
GROUPS = 4


def main():
    names = sys.argv[1:] or list(TESTS)
    if names == ["update"] and len(sys.argv) == 2:
        names = [name for name in TESTS if name not in NEEDS_WEB]
    unknown = [name for name in names if name not in TESTS]
    if unknown:
        sys.exit(f"There's no test called {', '.join(unknown)}")
    groups = [[] for _ in range(min(GROUPS, len(names)))]
    for name in sorted(set(names), key=lambda name: -TESTS[name]): # the longest first, each to the emptiest group
        min(groups, key=lambda group: sum(TESTS[test] for test in group)).append(name)
    print(json.dumps([" ".join(group) for group in groups if group]))


main()
