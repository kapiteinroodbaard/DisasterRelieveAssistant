#!/usr/bin/env bash
# Bumpt de versie (semver), bouwt een ondertekende release-APK en kopieert die naar dist/ en ~/Sync/apps/Apks.
# Gebruik: scripts/release.sh patch|minor|major
set -euo pipefail
cd "$(dirname "$0")/.."

KIND="${1:-}"
case "$KIND" in patch|minor|major) ;; *) echo "Gebruik: $0 patch|minor|major" >&2; exit 2 ;; esac

GRADLE_FILE=app/build.gradle.kts
CUR=$(grep -oP 'versionName = "\K[0-9]+\.[0-9]+\.[0-9]+' "$GRADLE_FILE")
IFS=. read -r MA MI PA <<<"$CUR"
case "$KIND" in
  major) MA=$((MA+1)); MI=0; PA=0 ;;
  minor) MI=$((MI+1)); PA=0 ;;
  patch) PA=$((PA+1)) ;;
esac
NEW="$MA.$MI.$PA"
CODE=$((MA*10000 + MI*100 + PA))
sed -i -E "s/versionName = \"[0-9]+\.[0-9]+\.[0-9]+\"/versionName = \"$NEW\"/; s/versionCode = [0-9]+/versionCode = $CODE/" "$GRADLE_FILE"
echo "Versie: $CUR -> $NEW (versionCode $CODE)"

export JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk-21.0.12+8}"
export PATH="$JAVA_HOME/bin:$PATH"
[ -f keystore.properties ] || { echo "keystore.properties ontbreekt: kan niet ondertekenen" >&2; exit 1; }
# Altijd schoon bouwen: oude uitvoer (bijv. van uitgezette taken) mag niet in de APK belanden (reproduceerbaar).
./gradlew --no-daemon -q clean checkNoProprietaryDeps :app:assembleRelease

APK="app/build/outputs/apk/release/DisasterRelieveAssistant-v$NEW.apk"
SDK=$(grep -oP 'sdk.dir=\K.*' local.properties)
APKSIGNER=$(ls -d "$SDK"/build-tools/*/apksigner | sort -V | tail -1)
"$APKSIGNER" verify "$APK"
mkdir -p dist
cp "$APK" dist/
echo "Klaar: dist/DisasterRelieveAssistant-v$NEW.apk"

# Ook naar de gesynchroniseerde map, zodat de APK op andere toestellen klaarstaat (overschrijfbaar met DRA_APK_COPY_DIR).
COPY_DIR="${DRA_APK_COPY_DIR:-$HOME/Sync/apps/Apks}"
if [ -d "$COPY_DIR" ]; then
  cp "$APK" "$COPY_DIR/"
  echo "Gekopieerd naar: $COPY_DIR/DisasterRelieveAssistant-v$NEW.apk"
else
  echo "Let op: $COPY_DIR bestaat niet; niet gekopieerd." >&2
fi
