#!/usr/bin/env bash
set -euo pipefail
adb install -r dist/TuneCard-Native.apk
adb install -r test-apk/app-debug-androidTest.apk
adb shell am start -W -n com.tunecard.nativeapp/.MainActivity
adb shell pidof com.tunecard.nativeapp
adb shell am force-stop com.tunecard.nativeapp
adb shell am instrument -w com.tunecard.nativeapp.test/com.tunecard.nativeapp.ExportSmokeTest | tee smoke-log.txt
grep -q TUNECARD_EXPORT_SMOKE_PASS smoke-log.txt
! grep -q TUNECARD_EXPORT_SMOKE_FAIL smoke-log.txt
