#!/usr/bin/env bash
# Each line that stops a service starting by itself is taken out of the sample app in turn, and the
# release build has to refuse. With every line in place it has to pass.
set -euo pipefail
cd "$(dirname "$0")/.."
manifest=sample/src/services/AndroidManifest.xml
kept=$(mktemp)
cp "$manifest" "$kept"
trap 'cp "$kept" "$manifest"; rm -f "$kept"' EXIT
build() { ./gradlew :sample:lintVitalServicesRelease -Pconsentkit.allowAwaitingOwner=ci 2>&1; }

build >/dev/null || { echo "FAIL: the sample does not pass with every line in place"; exit 1; }
for flag in firebase_analytics_collection_enabled firebase_crashlytics_collection_enabled \
            com.facebook.sdk.AutoInitEnabled com.facebook.sdk.AutoLogAppEventsEnabled \
            com.facebook.sdk.AdvertiserIDCollectionEnabled io.sentry.auto-init; do
    cp "$kept" "$manifest"
    grep -q "\"$flag\"" "$manifest" || { echo "FAIL: the sample has no $flag"; exit 1; }
    sed -i "/\"$flag\"/d" "$manifest"
    if out=$(build); then echo "FAIL: a release was built without $flag"; exit 1; fi
    grep -q "starts by itself.*android:name=\"$flag\"" <<<"$out" \
        || { echo "FAIL: the build failed without naming $flag"; echo "$out" | tail -40; exit 1; }
    echo "ok: refused without $flag"
done
cp "$kept" "$manifest"
grep -q 'tools:node="remove"' "$manifest" || { echo "FAIL: the sample does not take Meta's starter out"; exit 1; }
sed -i 's/ *tools:node="remove" \/>/ android:exported="false" \/>/' "$manifest"
if out=$(build); then echo "FAIL: a release was built with Meta's starter in it"; exit 1; fi
grep -q 'Meta starts by itself' <<<"$out" \
    || { echo "FAIL: the build failed without naming Meta's starter"; echo "$out" | tail -40; exit 1; }
echo "ok: refused with Meta's starter in"
