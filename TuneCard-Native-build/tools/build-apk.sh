#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [ -z "$SDK" ] || [ ! -f "$SDK/platforms/android-35/android.jar" ]; then
  echo 'Android SDK Platform 35 is required. Set ANDROID_SDK_ROOT.' >&2; exit 1
fi
BT="$SDK/build-tools/35.0.0"
if [ ! -x "$BT/apksigner" ]; then
  echo 'Android SDK Build Tools 35.0.0 is required.' >&2; exit 1
fi
command -v gradle >/dev/null || { echo 'Gradle 8.9 is required.' >&2; exit 1; }
bash tests/run.sh
gradle --no-daemon --stacktrace :app:assembleDebug :app:assembleDebugAndroidTest
apk=app/build/outputs/apk/debug/app-debug.apk
"$BT/apksigner" verify --verbose "$apk"
"$BT/zipalign" -c 4 "$apk"
mkdir -p dist
cp "$apk" dist/TuneCard-Native.apk
(cd dist && sha256sum TuneCard-Native.apk > TuneCard-Native.apk.sha256)
echo 'Verified signed build: dist/TuneCard-Native.apk'
