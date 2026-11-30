#!/usr/bin/env bash
# Publiceert de laatst gebouwde release voor F-Droid: tag v<versionName> op HEAD, push naar GitHub en een GitHub-release
# met de ondertekende APK. F-Droid bouwt de tag na en publiceert onze APK als die bit-voor-bit gelijk is
# (reproduceerbare build, zie fdroiddata metadata/org.disasterrelieveassistant.yml).
# Volgorde: scripts/release.sh <soort> -> changelog in fastlane -> commit -> scripts/publish.sh
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION=$(grep -oP 'versionName = "\K[0-9]+\.[0-9]+\.[0-9]+' app/build.gradle.kts)
CODE=$(grep -oP 'versionCode = \K[0-9]+' app/build.gradle.kts)
APK="dist/DisasterRelieveAssistant-v$VERSION.apk"
NOTES="fastlane/metadata/android/nl-NL/changelogs/$CODE.txt"

[ -z "$(git status --porcelain)" ] || { echo "Werkmap is niet schoon: eerst committen" >&2; exit 1; }
[ -f "$APK" ] || { echo "$APK ontbreekt: eerst scripts/release.sh" >&2; exit 1; }
[ -f "$NOTES" ] || { echo "$NOTES ontbreekt: schrijf eerst de changelog" >&2; exit 1; }

git tag -a "v$VERSION" -m "Rampenhulp $VERSION"
git push origin HEAD "v$VERSION"
gh release create "v$VERSION" "$APK" --title "Rampenhulp $VERSION" --notes-file "$NOTES"
echo "Gepubliceerd: v$VERSION"
