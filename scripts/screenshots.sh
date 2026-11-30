#!/usr/bin/env bash
# Maakt de screenshots voor F-Droid (fastlane/metadata/android/en-US/images/phoneScreenshots) op een draaiende
# emulator of een aangesloten toestel met internet. Wist eerst de app-data: niet op een toestel met echte gegevens!
# Gebruik: scripts/screenshots.sh
set -euo pipefail
cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk-21.0.12+8}"
ADB="${ADB:-$HOME/Android/Sdk/platform-tools/adb}"
PKG=org.disasterrelieveassistant
OUT=fastlane/metadata/android/en-US/images/phoneScreenshots

"$ADB" wait-for-device
./gradlew -q :app:installDebug :app:installDebugAndroidTest
"$ADB" shell pm clear "$PKG" >/dev/null
# Nederlandse datums, en wat de app anders als probleem bij "Delen" meldt (accubesparing, Bluetooth uit).
"$ADB" shell cmd locale set-system-locales nl-NL >/dev/null || true
"$ADB" shell dumpsys deviceidle whitelist +"$PKG" >/dev/null
"$ADB" shell svc bluetooth enable || true

# Rustige statusbalk: vaste tijd, volle accu, geen meldingen.
"$ADB" shell settings put global sysui_demo_allowed 1
demo() { "$ADB" shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 1200
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4 -e mobile show -e level 4
demo notifications -e visible false

"$ADB" shell am instrument -w -e screenshots true -e class "$PKG.ScreenshotTest" "$PKG.test/androidx.test.runner.AndroidJUnitRunner"

mkdir -p "$OUT"
rm -f "$OUT"/*.png
"$ADB" pull "/sdcard/Android/data/$PKG/files/screenshots/." "$OUT/" >/dev/null
demo exit
ls -l "$OUT"
