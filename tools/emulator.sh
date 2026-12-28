#!/usr/bin/env bash
# Starts a simulated phone of the given Android version and waits until it is up. For CI.
set -euo pipefail
api=$1
image="system-images;android-$api;default;x86_64"
tools="$ANDROID_HOME/cmdline-tools/latest/bin"
adb="$ANDROID_HOME/platform-tools/adb"
# Said to both tools: on some runners each would pick its own folder for the simulated phone.
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
(yes || true) | "$tools/sdkmanager" --licenses >/dev/null
"$tools/sdkmanager" "$image" "platform-tools" "emulator" >/dev/null
echo no | "$tools/avdmanager" create avd -n ci -k "$image" -d pixel_5 --force
"$ANDROID_HOME/emulator/emulator" -avd ci -no-window -no-audio -no-boot-anim -no-snapshot \
    -gpu swiftshader_indirect >emulator.log 2>&1 &
emulator=$!
trap 'if [ $? -ne 0 ]; then echo "--- emulator.log"; tail -n 80 emulator.log; fi' EXIT
for _ in $(seq 300); do
    if ! kill -0 "$emulator" 2>/dev/null; then
        echo "The simulated phone stopped while starting."
        exit 1
    fi
    booted=$("$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)
    [ "$booted" = 1 ] && break
    sleep 2
done
[ "${booted:-}" = 1 ] || { echo "The simulated phone did not start in 10 minutes."; exit 1; }
# "Booted" comes before the phone has finished what it does at start; the first tests ran into it.
timeout 180 "$adb" shell am wait-for-broadcast-idle >/dev/null || true
for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
    "$adb" shell settings put global "$scale" 0
done
# A new phone may put a dialog or its lock screen over the app, which takes the focus from it.
"$adb" shell settings put global hide_error_dialogs 1
"$adb" shell wm dismiss-keyguard
"$adb" shell input keyevent 82
"$adb" shell input keyevent KEYCODE_HOME
