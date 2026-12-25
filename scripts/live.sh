#!/usr/bin/env bash
# Baut, installiert und startet eine Live-Testklasse aus dem Paket nachweis: scripts/live.sh StartTest [muster] [-e name wert …]
# Gibt das Ergebnis und die Logzeilen mit dem Muster aus. Gerät über ANDROID_SERIAL, sonst der eigene Emulator.
set -euo pipefail
klasse=$1 muster=${2:-.}; shift $(($# > 1 ? 2 : 1))
cd "$(dirname "$0")/.."
export ANDROID_SERIAL=${ANDROID_SERIAL:-emulator-5558}
adb=${ADB:-$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe}
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest -q 2>&1 | { grep -E "^e:|error:|FAILED" || true; }
MSYS_NO_PATHCONV=1 "$adb" install -r -d app/build/outputs/apk/debug/app-debug.apk >/dev/null
MSYS_NO_PATHCONV=1 "$adb" install -r -d app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
MSYS_NO_PATHCONV=1 "$adb" logcat -G 16M # sonst verdrängen lange Läufe die ersten Ergebniszeilen
MSYS_NO_PATHCONV=1 "$adb" logcat -c
MSYS_NO_PATHCONV=1 "$adb" shell am instrument -w -e class "de.ranger.alltube.nachweis.$klasse" "$@" de.ranger.alltube.test/androidx.test.runner.AndroidJUnitRunner |
    tr -d '\r' | { grep -E '^OK|^Tests run|^[0-9]+\)|Error|Exception' || true; } | head -20
MSYS_NO_PATHCONV=1 "$adb" logcat -d -v raw -s AllTube:I | { grep -E "$muster" || true; }
