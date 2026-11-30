#!/usr/bin/env python3
"""Zet versie, versionCode en commit in fdroid/org.disasterrelieveassistant.yml (de build en CurrentVersion).

Gebruik: scripts/fdroid_metadata.py <versionName> <versionCode> <commit>. Wordt door scripts/publish.sh aangeroepen
na het taggen, omdat de commit-hash pas dan vaststaat. Raakt alleen die regels aan; de rest van het bestand blijft.
"""
import re
import sys
from pathlib import Path

name, code, commit = sys.argv[1:4]
if not (re.fullmatch(r"\d+\.\d+\.\d+", name) and code.isdigit() and re.fullmatch(r"[0-9a-f]{40}", commit)):
    sys.exit("Gebruik: fdroid_metadata.py <x.y.z> <versionCode> <volledige commit-hash>")

path = Path(__file__).resolve().parent.parent / "fdroid" / "org.disasterrelieveassistant.yml"
text = path.read_text()
for pattern, value in [
    (r"(?m)^(  - versionName: ).*$", name),
    (r"(?m)^(    versionCode: ).*$", code),
    (r"(?m)^(    commit: ).*$", commit),
    (r"(?m)^(CurrentVersion: ).*$", name),
    (r"(?m)^(CurrentVersionCode: ).*$", code),
]:
    text, n = re.subn(pattern, lambda m: m.group(1) + value, text)
    if n != 1:
        sys.exit(f"Verwachtte precies één regel voor {pattern!r} in {path}, vond {n}")
path.write_text(text)
print(f"{path.name}: {name} ({code}) op {commit[:7]}")
