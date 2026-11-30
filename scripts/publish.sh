#!/usr/bin/env bash
# Publiceert de laatst gebouwde release voor F-Droid: tag v<versionName> op HEAD, push naar GitHub en een GitHub-release
# met de ondertekende APK. F-Droid bouwt de tag na en publiceert onze APK als die bit-voor-bit gelijk is
# (reproduceerbare build, zie fdroiddata metadata/org.disasterrelieveassistant.yml).
# Werkt daarna fdroid/org.disasterrelieveassistant.yml bij (versie, versionCode, getagde commit) en commit dat.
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
scripts/fdroid_metadata.py "$VERSION" "$CODE" "$(git rev-parse "v$VERSION^{commit}")"
git add fdroid/org.disasterrelieveassistant.yml
git commit -q -m "F-Droid-metadata naar $VERSION" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
git push origin HEAD "v$VERSION"
gh release create "v$VERSION" "$APK" --title "Rampenhulp $VERSION" --notes-file "$NOTES"
echo "Gepubliceerd: v$VERSION"
