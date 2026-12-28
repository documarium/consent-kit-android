#!/usr/bin/env bash
# Runs the screen tests on the phone that is connected and keeps their pictures.
set -euo pipefail
cd "$(dirname "$0")/.."
adb="${ANDROID_HOME:?}/platform-tools/adb"
./gradlew :consentkit:assembleDebugAndroidTest
"$adb" install -t consentkit/build/outputs/apk/androidTest/debug/consentkit-debug-androidTest.apk
# Some simulated phones refuse to clear their log; only the draw times are read from it.
"$adb" logcat -c || true
"$adb" shell am instrument -w com.documarium.consent.test/androidx.test.runner.AndroidJUnitRunner \
    | tee phone-tests.txt
mkdir -p pictures
"$adb" pull /sdcard/Android/data/com.documarium.consent.test/files/. pictures/ || true
"$adb" logcat -d -s ConsentKitTest | tee pictures/draw-times.txt
if ! grep -q '^OK (' phone-tests.txt; then
    echo "--- what has the focus, and what the phone said about it"
    "$adb" shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp|mTopFocusedDisplayId' || true
    "$adb" logcat -d | grep -E 'ANR in|FocusEvent|Focus request|WindowManager.*[Ff]ocus' | tail -n 40 || true
    exit 1
fi
